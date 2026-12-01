package pe.com.eclipsesuites.service.impl;

import com.google.common.base.Preconditions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ReservaReporteRepository;
import pe.com.eclipsesuites.dto.DashboardReporte;
import pe.com.eclipsesuites.dto.DashboardReporte.HabitacionesPorEstado;
import pe.com.eclipsesuites.dto.DashboardReporte.IngresoFranja;
import pe.com.eclipsesuites.dto.DashboardReporte.IngresoHora;
import pe.com.eclipsesuites.dto.DashboardReporte.IngresoMetodo;
import pe.com.eclipsesuites.dto.DashboardReporte.IngresoSuite;
import pe.com.eclipsesuites.dto.DashboardReporte.UsoHabitacion;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.service.IReporteDashboardService;
import pe.com.eclipsesuites.service.IReporteExcelService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Dashboard gerencial. Los ingresos salen de las reservas pagadas (confirmadas o con
 * check-in), agrupadas por la hora de ingreso de la estadía; el monto de cada reserva ya
 * incluye las ampliaciones de tiempo confirmadas. La ocupación actual cuenta las
 * habitaciones con una reserva en check-in vigente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReporteDashboardServiceImpl implements IReporteDashboardService {

    private static final String SIN_DATO = "SIN DATO";
    private static final int HORAS_POR_FRANJA = 6;
    private static final String[] NOMBRE_FRANJA = {"Madrugada", "Mañana", "Tarde", "Noche"};
    private static final String[] RANGO_FRANJA = {
            "00:00 - 05:59", "06:00 - 11:59", "12:00 - 17:59", "18:00 - 23:59"};
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal MINUTOS_POR_HORA = BigDecimal.valueOf(60);

    private final ReservaReporteRepository reservaReporteRepository;
    private final HabitacionRepository habitacionRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardReporte obtenerDashboard(LocalDate desde, LocalDate hasta) {
        Preconditions.checkArgument(desde != null && hasta != null, "El rango de fechas es obligatorio");
        Preconditions.checkArgument(!hasta.isBefore(desde),
                "La fecha final no puede ser anterior a la inicial");

        List<ReservaEstadia> reservas = reservaReporteRepository.findPorIngresoEntre(
                ReporteExcelServiceImpl.ESTADOS_PAGADOS,
                desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay());

        // Acumulados por hora de ingreso, método, suite y total
        BigDecimal[] montoPorHora = new BigDecimal[24];
        Arrays.fill(montoPorHora, BigDecimal.ZERO);
        long[] cantidadPorHora = new long[24];
        TreeMap<String, Acumulado> porMetodo = new TreeMap<>();
        TreeMap<String, Acumulado> porSuite = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;

        for (ReservaEstadia r : reservas) {
            int hora = r.getFechaInicio().getHour();
            BigDecimal monto = montoDe(r);
            montoPorHora[hora] = montoPorHora[hora].add(monto);
            cantidadPorHora[hora]++;
            total = total.add(monto);
            porMetodo.computeIfAbsent(nombreMetodo(r), k -> new Acumulado()).sumar(monto);
            porSuite.computeIfAbsent(nombreSuite(r), k -> new Acumulado()).sumar(monto);
        }

        long totalReservas = reservas.size();
        BigDecimal ticketPromedio = totalReservas == 0
                ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(totalReservas), 2, RoundingMode.HALF_UP);

        // Barras por hora
        BigDecimal maximoHora = Arrays.stream(montoPorHora).reduce(BigDecimal.ZERO, BigDecimal::max);
        List<IngresoHora> porHora = new ArrayList<>(24);
        for (int hora = 0; hora < 24; hora++) {
            porHora.add(new IngresoHora(hora, montoPorHora[hora], cantidadPorHora[hora],
                    porcentaje(montoPorHora[hora], maximoHora)));
        }

        // Barras por franja
        int franjas = 24 / HORAS_POR_FRANJA;
        BigDecimal[] montoPorFranja = new BigDecimal[franjas];
        Arrays.fill(montoPorFranja, BigDecimal.ZERO);
        long[] cantidadPorFranja = new long[franjas];
        for (int hora = 0; hora < 24; hora++) {
            int franja = hora / HORAS_POR_FRANJA;
            montoPorFranja[franja] = montoPorFranja[franja].add(montoPorHora[hora]);
            cantidadPorFranja[franja] += cantidadPorHora[hora];
        }
        BigDecimal maximoFranja = Arrays.stream(montoPorFranja).reduce(BigDecimal.ZERO, BigDecimal::max);
        List<IngresoFranja> porFranja = new ArrayList<>(franjas);
        for (int i = 0; i < franjas; i++) {
            porFranja.add(new IngresoFranja(NOMBRE_FRANJA[i], RANGO_FRANJA[i], montoPorFranja[i],
                    cantidadPorFranja[i], porcentaje(montoPorFranja[i], maximoFranja)));
        }

        // Hora pico y hora valle: solo entre horas con movimiento
        Integer horaPico = null;
        Integer horaValle = null;
        for (int hora = 0; hora < 24; hora++) {
            if (cantidadPorHora[hora] == 0) {
                continue;
            }
            if (horaPico == null || montoPorHora[hora].compareTo(montoPorHora[horaPico]) > 0) {
                horaPico = hora;
            }
            if (horaValle == null || montoPorHora[hora].compareTo(montoPorHora[horaValle]) < 0) {
                horaValle = hora;
            }
        }

        List<IngresoMetodo> ingresosPorMetodo = porMetodo.entrySet().stream()
                .map(e -> new IngresoMetodo(e.getKey(), e.getValue().monto, e.getValue().cantidad))
                .toList();
        List<IngresoSuite> ingresosPorSuite = porSuite.entrySet().stream()
                .map(e -> new IngresoSuite(e.getKey(), e.getValue().monto, e.getValue().cantidad))
                .sorted(Comparator.comparing(IngresoSuite::monto).reversed()
                        .thenComparing(IngresoSuite::suite))
                .toList();

        // Habitaciones: uso en el rango, ocupación actual y estado del rack
        List<Habitacion> habitaciones = habitacionRepository.findAllConTipo();
        List<UsoHabitacion> usoPorHabitacion = calcularUsoPorHabitacion(habitaciones, reservas);

        LocalDateTime ahora = LocalDateTime.now(IReporteExcelService.ZONA_HOTEL);
        Set<Integer> habitacionesConHuesped = new HashSet<>();
        for (ReservaEstadia r : reservaReporteRepository.findEnCurso(EstadoReserva.CHECKED_IN, ahora)) {
            if (r.getHabitacion() != null) {
                habitacionesConHuesped.add(r.getHabitacion().getId());
            }
        }
        long totalHabitaciones = habitaciones.size();
        long ocupadas = habitacionesConHuesped.size();
        double tasaOcupacion = totalHabitaciones == 0 ? 0d : (double) ocupadas / totalHabitaciones;

        TreeMap<String, Long> porEstado = habitaciones.stream().collect(Collectors.groupingBy(
                h -> normalizar(h.getEstadoRack()), TreeMap::new, Collectors.counting()));
        List<HabitacionesPorEstado> habitacionesPorEstado = porEstado.entrySet().stream()
                .map(e -> new HabitacionesPorEstado(e.getKey(), e.getValue(),
                        totalHabitaciones == 0 ? 0 : (int) Math.round(100.0 * e.getValue() / totalHabitaciones)))
                .toList();

        log.info("Dashboard generado {} a {}: {} reservas pagadas", desde, hasta, totalReservas);
        return new DashboardReporte(desde, hasta, total, totalReservas, ticketPromedio,
                porHora, porFranja, horaPico, horaValle, ingresosPorMetodo, ingresosPorSuite,
                usoPorHabitacion, totalHabitaciones, ocupadas, tasaOcupacion, habitacionesPorEstado);
    }

    // ------------------------------------------------------------------ Utilidades

    /** Reservas, horas reservadas e ingresos por habitación; incluye las que no tuvieron reservas. */
    private static List<UsoHabitacion> calcularUsoPorHabitacion(List<Habitacion> habitaciones,
                                                                List<ReservaEstadia> reservas) {
        Map<Integer, Acumulado> porHabitacion = new HashMap<>();
        for (ReservaEstadia r : reservas) {
            if (r.getHabitacion() == null) {
                continue;
            }
            Acumulado acumulado = porHabitacion.computeIfAbsent(r.getHabitacion().getId(), k -> new Acumulado());
            acumulado.sumar(montoDe(r));
            acumulado.minutos += Duration.between(r.getFechaInicio(), r.getFechaFin()).toMinutes();
        }
        return habitaciones.stream()
                .map(h -> {
                    Acumulado a = porHabitacion.getOrDefault(h.getId(), new Acumulado());
                    BigDecimal horas = BigDecimal.valueOf(a.minutos)
                            .divide(MINUTOS_POR_HORA, 1, RoundingMode.HALF_UP);
                    return new UsoHabitacion(h.getNumHabitacion(),
                            StringUtils.defaultIfBlank(h.getTipoHabitacion().getNombreTematico(), SIN_DATO),
                            a.cantidad, horas, a.monto, a.cantidad == 0);
                })
                .sorted(Comparator.comparing(UsoHabitacion::monto).reversed()
                        .thenComparing(UsoHabitacion::numero))
                .toList();
    }

    private static BigDecimal montoDe(ReservaEstadia r) {
        return r.getMontoTotal() == null ? BigDecimal.ZERO : r.getMontoTotal();
    }

    private static String nombreMetodo(ReservaEstadia r) {
        return r.getMetodoPago() == null ? SIN_DATO : r.getMetodoPago().name();
    }

    private static String nombreSuite(ReservaEstadia r) {
        return StringUtils.defaultIfBlank(r.getTipoHabitacion().getNombreTematico(), SIN_DATO);
    }

    private static String normalizar(String valor) {
        String limpio = StringUtils.trimToEmpty(valor);
        return limpio.isEmpty() ? SIN_DATO : StringUtils.upperCase(limpio, Locale.ROOT);
    }

    /** Porcentaje de 0 a 100 respecto al máximo; un valor positivo nunca queda en 0 para que la barra se vea. */
    private static int porcentaje(BigDecimal valor, BigDecimal maximo) {
        if (maximo.signum() <= 0 || valor.signum() <= 0) {
            return 0;
        }
        int porcentaje = valor.multiply(CIEN).divide(maximo, 0, RoundingMode.HALF_UP).intValue();
        return Math.max(1, porcentaje);
    }

    private static final class Acumulado {
        private BigDecimal monto = BigDecimal.ZERO;
        private long cantidad;
        private long minutos;

        private void sumar(BigDecimal valor) {
            monto = monto.add(valor);
            cantidad++;
        }
    }
}
