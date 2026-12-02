package pe.com.eclipsesuites.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ReservaEstadiaRepository;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.IReservaService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/empleado/api/habitaciones")
@RequiredArgsConstructor
public class EmpleadoHabitacionesApiController {
    private final HabitacionRepository habitacionRepository;
    private final ReservaEstadiaRepository reservaEstadiaRepository;
    private final IReservaService reservaService;

    /** Estados que ocupan una suite en el calendario. */
    private static final List<EstadoReserva> ESTADOS_OCUPADOS =
            List.of(EstadoReserva.CONFIRMADA, EstadoReserva.CHECKED_IN);

    /** Imagen genérica del catálogo cuando la suite no tiene fotos publicadas. */
    private static final String IMAGEN_POR_DEFECTO = "/img/habitaciones/suite-basica.webp";

    public record HabitacionVista(Integer id, String numero, Short piso,
                                 String tipo, String estado, String imagen) {}

    public record DiaCalendario(int dia, String estado, Long reservaId, String huesped) {}

    public record FilaCalendario(Integer id, String numero, Short piso, String tipo,
                                 String estadoRack, List<DiaCalendario> dias) {}

    public record CalendarioVista(int anio, int mes, int dias, String hoy,
                                  List<FilaCalendario> habitaciones) {}

    public record ReservaOcupacion(Long id, String inicio, String fin, String estado,
                                    String huesped) {}

    public record OcupacionHabitacionVista(Integer id, String numero, int anio, int mes,
                                            int dias, String hoy, String estadoRack,
                                            List<ReservaOcupacion> reservas) {}

    public record CheckInRecepcionVista(Long reservaId, String estado) {}

    @GetMapping
    public ResponseEntity<List<HabitacionVista>> listar() {
        List<HabitacionVista> habitaciones = habitacionRepository.findAll().stream()
            .sorted(Comparator.comparing(Habitacion::getNumHabitacion))
            .map(h -> new HabitacionVista(h.getId(), h.getNumHabitacion(), h.getPiso(),
                h.getTipoHabitacion() == null ? "Sin tipo" : h.getTipoHabitacion().getNombreTematico(),
                h.getEstadoRack(),
                imagen(h.getTipoHabitacion())))
            .toList();
        return ResponseEntity.ok(habitaciones);
    }

    /**
     * Rejilla mensual de ocupación por suite: una fila por habitación y una
     * celda por día. Las celdas ocupadas traen la reserva y el huésped; el día
     * de hoy refleja además el estado del rack (limpieza o avería).
     */
    @GetMapping("/calendario")
    public ResponseEntity<CalendarioVista> calendario(@RequestParam int anio, @RequestParam int mes) {
        if (anio < 2000 || anio > 2100 || mes < 1 || mes > 12) {
            return ResponseEntity.badRequest().build();
        }
        LocalDate primerDia = LocalDate.of(anio, mes, 1);
        LocalDateTime inicio = primerDia.atStartOfDay();
        LocalDateTime fin = inicio.plusMonths(1);
        int totalDias = primerDia.lengthOfMonth();
        LocalDate hoy = LocalDate.now();

        Map<Integer, List<ReservaEstadia>> porHabitacion = reservaEstadiaRepository
                .buscarSolapadasEntre(ESTADOS_OCUPADOS, inicio, fin).stream()
                .collect(Collectors.groupingBy(r -> r.getHabitacion().getId()));

        List<FilaCalendario> filas = habitacionRepository.findAll().stream()
                .sorted(Comparator.comparing(Habitacion::getNumHabitacion))
                .map(h -> new FilaCalendario(h.getId(), h.getNumHabitacion(), h.getPiso(),
                        h.getTipoHabitacion() == null ? "Sin tipo" : h.getTipoHabitacion().getNombreTematico(),
                        h.getEstadoRack(),
                        construirDias(h, porHabitacion.getOrDefault(h.getId(), List.of()),
                                anio, mes, totalDias, hoy)))
                .collect(Collectors.toList());

        return ResponseEntity.ok(new CalendarioVista(anio, mes, totalDias,
                hoy.toString(), filas));
    }

    @GetMapping("/{id}/ocupacion")
    public ResponseEntity<OcupacionHabitacionVista> ocupacion(
            @PathVariable("id") Integer id, @RequestParam int anio, @RequestParam int mes) {
        if (anio < 2000 || anio > 2100 || mes < 1 || mes > 12) {
            return ResponseEntity.badRequest().build();
        }
        Habitacion habitacion = habitacionRepository.findById(id).orElse(null);
        if (habitacion == null) {
            return ResponseEntity.notFound().build();
        }

        LocalDate primerDia = LocalDate.of(anio, mes, 1);
        LocalDateTime inicio = primerDia.atStartOfDay();
        LocalDateTime fin = inicio.plusMonths(1);
        List<ReservaOcupacion> reservas = reservaEstadiaRepository
                .buscarOcupacionDeHabitacion(id, ESTADOS_OCUPADOS, inicio, fin).stream()
                .map(reserva -> new ReservaOcupacion(reserva.getId(),
                        reserva.getFechaInicio().toString(), reserva.getFechaFin().toString(),
                        reserva.getEstadoReserva().name(), nombreHuesped(reserva)))
                .toList();

        return ResponseEntity.ok(new OcupacionHabitacionVista(id, habitacion.getNumHabitacion(),
                anio, mes, primerDia.lengthOfMonth(), LocalDate.now().toString(),
                habitacion.getEstadoRack(), reservas));
    }

    @PostMapping("/{id}/reservas/{reservaId}/check-in")
    public ResponseEntity<CheckInRecepcionVista> registrarCheckIn(
            @PathVariable("id") Integer habitacionId, @PathVariable Long reservaId) {
        ReservaEstadia reserva = reservaService.registrarCheckInRecepcion(reservaId, habitacionId);
            return ResponseEntity.ok(new CheckInRecepcionVista(
                    reserva.getId(), reserva.getEstadoReserva().name()));
    }

    private List<DiaCalendario> construirDias(Habitacion habitacion,
                                              List<ReservaEstadia> reservas,
                                              int anio, int mes, int totalDias,
                                              LocalDate hoy) {
        List<DiaCalendario> dias = new ArrayList<>(totalDias);
        for (int dia = 1; dia <= totalDias; dia++) {
            LocalDate fecha = LocalDate.of(anio, mes, dia);
            LocalDateTime diaInicio = fecha.atStartOfDay();
            LocalDateTime diaFin = diaInicio.plusDays(1);
            ReservaEstadia ocupante = reservas.stream()
                    .filter(r -> r.getFechaInicio().isBefore(diaFin)
                            && r.getFechaFin().isAfter(diaInicio))
                    .findFirst()
                    .orElse(null);
            if (ocupante != null) {
                dias.add(new DiaCalendario(dia, "OCUPADA", ocupante.getId(),
                        nombreHuesped(ocupante)));
            } else {
                dias.add(new DiaCalendario(dia, estadoRackDelDia(habitacion, dia, hoy),
                        null, null));
            }
        }
        return dias;
    }

    /** El estado del rack solo interesa para el día de hoy y si no hay reserva. */
    private String estadoRackDelDia(Habitacion habitacion, int dia, LocalDate hoy) {
        if (dia != hoy.getDayOfMonth()) {
            return "LIBRE";
        }
        String estado = habitacion.getEstadoRack() == null ? "" : habitacion.getEstadoRack().toUpperCase();
        if (estado.contains("OCUP")) {
            return "OCUPADA";
        }
        if (estado.contains("LIMPI")) {
            return "LIMPIEZA";
        }
        if (estado.contains("AVERIA")) {
            return "AVERIA";
        }
        return "LIBRE";
    }

    private String nombreHuesped(ReservaEstadia reserva) {
        if (reserva.getCliente() == null) {
            return "Sin huésped";
        }
        String nombre = (reserva.getCliente().getNombre() == null ? "" : reserva.getCliente().getNombre().trim());
        String apellido = (reserva.getCliente().getApellido() == null ? "" : reserva.getCliente().getApellido().trim());
        String completo = (nombre + " " + apellido).trim();
        return completo.isEmpty() ? "Sin huésped" : completo;
    }

    /**
     * Devuelve la primera foto de la suite. {@code galeriaFotos} admite una URL
     * simple o una lista JSON; un {@code "[]"} (sin fotos) y los casos nulos o
     * en blanco caen a la imagen de placeholder.
     */
    private String imagen(TipoHabitacion tipo) {
        if (tipo == null || tipo.getGaleriaFotos() == null || tipo.getGaleriaFotos().isBlank()) {
            return IMAGEN_POR_DEFECTO;
        }
        String galeria = tipo.getGaleriaFotos().trim();
        if (galeria.startsWith("[")) {
            int inicio = galeria.indexOf('"');
            int fin = inicio < 0 ? -1 : galeria.indexOf('"', inicio + 1);
            return inicio >= 0 && fin > inicio
                    ? galeria.substring(inicio + 1, fin)
                    : IMAGEN_POR_DEFECTO;
        }
        return galeria;
    }
}
