package pe.com.eclipsesuites.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ReservaReporteRepository;
import pe.com.eclipsesuites.dto.DashboardReporte;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TipoHabitacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteDashboardServiceImplTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 16);

    private static final TipoHabitacion SUITE_A = TipoHabitacion.builder().id(1).nombreTematico("Suite A").build();
    private static final TipoHabitacion SUITE_B = TipoHabitacion.builder().id(2).nombreTematico("Suite B").build();
    private static final Habitacion H101 = habitacion(1, "101", 1, SUITE_A, "OCUPADA");
    private static final Habitacion H201 = habitacion(2, "201", 2, SUITE_B, "LIBRE");
    private static final Habitacion H301 = habitacion(3, "301", 3, SUITE_A, "LIBRE");

    @Mock
    private ReservaReporteRepository reservaReporteRepository;

    @Mock
    private HabitacionRepository habitacionRepository;

    @InjectMocks
    private ReporteDashboardServiceImpl servicio;

    @Test
    void ingresos_seReparteEnFranjasHorasMetodosYSuites() {
        when(reservaReporteRepository.findPorIngresoEntre(any(), any(), any())).thenReturn(List.of(
                reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "30.00", 2, 0, 6),
                reserva(H201, SUITE_B, MetodoPagoReserva.YAPE, "50.00", 9, 0, 4),
                reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "100.00", 20, 0, 12),
                reserva(H201, SUITE_B, MetodoPagoReserva.YAPE, "40.00", 20, 30, 4)));
        when(reservaReporteRepository.findEnCurso(any(), any())).thenReturn(List.of());
        when(habitacionRepository.findAllConTipo()).thenReturn(List.of(H101, H201, H301));

        DashboardReporte d = servicio.obtenerDashboard(DIA, DIA);

        assertIgual("220", d.totalCobrado());
        assertEquals(4, d.reservasPagadas());
        assertIgual("55.00", d.ticketPromedio());

        // Franjas: Madrugada, Mañana, Tarde, Noche
        assertEquals(4, d.ingresosPorFranja().size());
        assertIgual("30", d.ingresosPorFranja().get(0).monto());
        assertIgual("50", d.ingresosPorFranja().get(1).monto());
        assertIgual("0", d.ingresosPorFranja().get(2).monto());
        assertIgual("140", d.ingresosPorFranja().get(3).monto());
        assertEquals("Noche", d.ingresosPorFranja().get(3).nombre());
        assertEquals(100, d.ingresosPorFranja().get(3).porcentajeBarra());
        assertEquals(0, d.ingresosPorFranja().get(2).porcentajeBarra());

        // Horas
        assertEquals(24, d.ingresosPorHora().size());
        assertEquals(20, d.horaPico());
        assertEquals(2, d.horaValle());
        assertEquals("20:00 - 20:59", d.rangoHoraPico());
        assertEquals("02:00 - 02:59", d.rangoHoraValle());
        assertIgual("140", d.ingresosPorHora().get(20).monto());
        assertEquals(2, d.ingresosPorHora().get(20).reservas());

        // Métodos de pago, ordenados por nombre
        assertEquals(2, d.ingresosPorMetodo().size());
        assertEquals("EFECTIVO", d.ingresosPorMetodo().get(0).metodo());
        assertIgual("130", d.ingresosPorMetodo().get(0).monto());
        assertEquals("YAPE", d.ingresosPorMetodo().get(1).metodo());
        assertIgual("90", d.ingresosPorMetodo().get(1).monto());
        assertEquals(2, d.ingresosPorMetodo().get(1).reservas());

        // Suites, de mayor a menor ingreso
        assertEquals(2, d.ingresosPorSuite().size());
        assertEquals("Suite A", d.ingresosPorSuite().get(0).suite());
        assertIgual("130", d.ingresosPorSuite().get(0).monto());
        assertEquals("Suite B", d.ingresosPorSuite().get(1).suite());
        assertEquals(2, d.ingresosPorSuite().get(1).reservas());
    }

    @Test
    void usoPorHabitacion_incluyeLasQueNoTuvieronReservas() {
        when(reservaReporteRepository.findPorIngresoEntre(any(), any(), any())).thenReturn(List.of(
                reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "30.00", 2, 0, 6),
                reserva(H201, SUITE_B, MetodoPagoReserva.YAPE, "50.00", 9, 0, 4),
                reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "100.00", 20, 0, 12)));
        when(reservaReporteRepository.findEnCurso(any(), any())).thenReturn(List.of());
        when(habitacionRepository.findAllConTipo()).thenReturn(List.of(H101, H201, H301));

        DashboardReporte d = servicio.obtenerDashboard(DIA, DIA);

        assertEquals(3, d.usoPorHabitacion().size());
        // Ordenadas por ingreso: 101 (130), 201 (50), 301 (0)
        var h101 = d.usoPorHabitacion().get(0);
        assertEquals("101", h101.numero());
        assertEquals("Suite A", h101.suite());
        assertEquals(2, h101.reservas());
        assertIgual("18", h101.horas());
        assertIgual("130", h101.monto());
        assertEquals(false, h101.sinMovimiento());

        var h201 = d.usoPorHabitacion().get(1);
        assertEquals("201", h201.numero());
        assertIgual("4", h201.horas());

        var h301 = d.usoPorHabitacion().get(2);
        assertEquals("301", h301.numero());
        assertEquals(0, h301.reservas());
        assertIgual("0", h301.monto());
        assertTrue(h301.sinMovimiento());
    }

    @Test
    void sinReservas_devuelveCerosYSinHorasPicoNiValle() {
        when(reservaReporteRepository.findPorIngresoEntre(any(), any(), any())).thenReturn(List.of());
        when(reservaReporteRepository.findEnCurso(any(), any())).thenReturn(List.of());
        when(habitacionRepository.findAllConTipo()).thenReturn(List.of());

        DashboardReporte d = servicio.obtenerDashboard(DIA, DIA);

        assertIgual("0", d.totalCobrado());
        assertEquals(0, d.reservasPagadas());
        assertIgual("0", d.ticketPromedio());
        assertNull(d.horaPico());
        assertNull(d.horaValle());
        assertEquals("Sin datos", d.rangoHoraPico());
        assertEquals(24, d.ingresosPorHora().size());
        assertEquals(4, d.ingresosPorFranja().size());
        assertTrue(d.ingresosPorSuite().isEmpty());
        assertTrue(d.usoPorHabitacion().isEmpty());
        assertEquals(0, d.tasaOcupacion(), 0.0001);
        assertEquals(0, d.totalHabitaciones());
    }

    @Test
    void consultaSoloReservasPagadasDesdeElInicioDelPrimerDiaHastaElFinDelUltimo() {
        LocalDate hasta = DIA.plusDays(2);
        when(reservaReporteRepository.findPorIngresoEntre(
                ReporteExcelServiceImpl.ESTADOS_PAGADOS,
                DIA.atStartOfDay(), hasta.plusDays(1).atStartOfDay())).thenReturn(List.of());
        when(reservaReporteRepository.findEnCurso(any(), any())).thenReturn(List.of());
        when(habitacionRepository.findAllConTipo()).thenReturn(List.of());

        DashboardReporte d = servicio.obtenerDashboard(DIA, hasta);

        assertEquals(DIA, d.desde());
        assertEquals(hasta, d.hasta());
        assertEquals("16/11/2026 - 18/11/2026", d.rangoTexto());
    }

    @Test
    void ocupacionActual_cuentaHabitacionesConCheckInVigente() {
        // Dos reservas en curso en la misma habitación (101) y otra en la 201: son 2 habitaciones
        when(reservaReporteRepository.findPorIngresoEntre(any(), any(), any())).thenReturn(List.of());
        when(reservaReporteRepository.findEnCurso(any(EstadoReserva.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "30.00", 2, 0, 6),
                        reserva(H101, SUITE_A, MetodoPagoReserva.EFECTIVO, "30.00", 3, 0, 6),
                        reserva(H201, SUITE_B, MetodoPagoReserva.YAPE, "50.00", 9, 0, 4)));
        when(habitacionRepository.findAllConTipo()).thenReturn(List.of(H101, H201, H301));

        DashboardReporte d = servicio.obtenerDashboard(DIA, DIA);

        assertEquals(3, d.totalHabitaciones());
        assertEquals(2, d.habitacionesOcupadas());
        assertEquals(2.0 / 3.0, d.tasaOcupacion(), 0.0001);
        // Estado del rack, aparte: LIBRE x2 y OCUPADA x1
        assertEquals(2, d.habitacionesPorEstado().size());
        assertEquals("LIBRE", d.habitacionesPorEstado().get(0).estado());
        assertEquals(67, d.habitacionesPorEstado().get(0).porcentaje());
        assertEquals("OCUPADA", d.habitacionesPorEstado().get(1).estado());
        assertEquals(33, d.habitacionesPorEstado().get(1).porcentaje());
    }

    @Test
    void rechazaRangoInvalido() {
        assertThrows(IllegalArgumentException.class, () -> servicio.obtenerDashboard(null, DIA));
        assertThrows(IllegalArgumentException.class, () -> servicio.obtenerDashboard(DIA, null));
        assertThrows(IllegalArgumentException.class, () -> servicio.obtenerDashboard(DIA, DIA.minusDays(1)));
        verifyNoInteractions(reservaReporteRepository, habitacionRepository);
    }

    // ---------------------------------------------------------------- utilidades

    private static void assertIgual(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real),
                "Se esperaba " + esperado + " pero fue " + real);
    }

    private static ReservaEstadia reserva(Habitacion habitacion, TipoHabitacion tipo,
                                          MetodoPagoReserva metodo, String monto,
                                          int hora, int minuto, int duracionHoras) {
        LocalDateTime inicio = LocalDateTime.of(DIA, LocalTime.of(hora, minuto));
        return ReservaEstadia.builder()
                .habitacion(habitacion)
                .tipoHabitacion(tipo)
                .metodoPago(metodo)
                .estadoReserva(EstadoReserva.CONFIRMADA)
                .montoTotal(new BigDecimal(monto))
                .fechaInicio(inicio)
                .fechaFin(inicio.plusHours(duracionHoras))
                .build();
    }

    private static Habitacion habitacion(int id, String numero, int piso, TipoHabitacion tipo, String estado) {
        return Habitacion.builder()
                .id(id)
                .numHabitacion(numero)
                .piso((short) piso)
                .tipoHabitacion(tipo)
                .estadoRack(estado)
                .build();
    }
}
