package pe.com.eclipsesuites.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dao.ReservaEstadiaRepository;
import pe.com.eclipsesuites.dao.AgendaNotificacionRepository;
import pe.com.eclipsesuites.dto.response.NotificacionEmpleadoDTO;
import pe.com.eclipsesuites.dto.response.PedidoItemResponseDTO;
import pe.com.eclipsesuites.dto.response.PedidoResponseDTO;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.AgendaNotificacion;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TipoAveria;
import pe.com.eclipsesuites.service.IRoomServiceService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Tablero de novedades del portal de empleados: junta las últimas reservas
 * web con las últimas comandas de room service para que recepción vea la
 * demanda y room service vea qué suites han hecho check-in.
 * (La ruta {@code /api/empleado/notificaciones} ya la ocupa el módulo de
 * agenda: {@link AgendaEmpleadoController}.)
 */
@RestController
@RequestMapping("/api/empleado/novedades")
@RequiredArgsConstructor
public class EmpleadoNotificacionesApiController {

    private static final int LIMITE_RESERVAS = 10;
    private static final int LIMITE_AVERIAS = 10;
    private static final int LIMITE_AVISOS = 18;

    private final ReservaEstadiaRepository reservaEstadiaRepository;
    private final AgendaNotificacionRepository agendaNotificacionRepository;
    private final OrdenLimpiezaRepository ordenLimpiezaRepository;
    private final ReporteAveriaRepository reporteAveriaRepository;
    private final IRoomServiceService roomServiceService;

    public record NotificacionesResponseDTO(ResumenNotificacionesDTO resumen,
                                            List<NotificacionEmpleadoDTO> notificaciones) {}

    public record ResumenNotificacionesDTO(long reservasNuevas,
                                           long pendientesCheckIn,
                                           long reservasEnCurso,
                                           long comandasActivas,
                                           long limpiezasActivas,
                                           long averiasAbiertas) {}

    @GetMapping
    public ResponseEntity<NotificacionesResponseDTO> notificaciones(Authentication authentication) {
        boolean esAdministrador = tieneRol(authentication, "ROLE_ADMIN");
        boolean esRecepcion = tieneRol(authentication, "ROLE_RECEPCION");
        boolean esLimpieza = tieneRol(authentication, "ROLE_LIMPIEZA");
        boolean esRoomService = tieneRol(authentication, "ROLE_ROOMSERVICE");
        boolean veTodo = esAdministrador || esRecepcion;
        List<NotificacionEmpleadoDTO> avisos = new ArrayList<>();
        List<PedidoResponseDTO> pedidos = List.of();
        long reservasNuevas = 0;
        long pendientesCheckIn = 0;
        long reservasEnCurso = 0;
        long limpiezasActivas = 0;
        long averiasAbiertas = 0;

        if (veTodo) {
            List<ReservaEstadia> reservas = reservaEstadiaRepository
                    .buscarRecientesConCliente(PageRequest.of(0, LIMITE_RESERVAS));
            pedidos = roomServiceService.listarPedidos();
            List<OrdenLimpieza> limpiezas = ordenLimpiezaRepository.buscarPorEstadosConHabitacion(
                    List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO));
            List<ReporteAveria> averias = reporteAveriaRepository
                    .buscarRecientes(PageRequest.of(0, LIMITE_AVERIAS));

            reservas.forEach(reserva -> avisos.add(avisoDeReserva(reserva, false)));
            pedidos.forEach(pedido -> avisos.add(avisoDeComanda(pedido)));
            limpiezas.forEach(orden -> avisos.add(avisoDeLimpieza(orden)));
            averias.forEach(averia -> avisos.add(avisoDeAveria(averia)));
            agendaNotificacionRepository.findTop20ByDestinatarioOrderByFechaDesc("RECEPCION")
                    .forEach(aviso -> avisos.add(avisoDePago(aviso)));

            reservasNuevas = reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.PENDIENTE_PAGO);
            pendientesCheckIn = reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.CONFIRMADA);
            reservasEnCurso = reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.CHECKED_IN);
            limpiezasActivas = ordenLimpiezaRepository.countByEstadoIn(
                    List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO));
            averiasAbiertas = reporteAveriaRepository.countByEstadoIn(
                    List.of(EstadoAveria.PENDIENTE, EstadoAveria.EN_PROCESO));
        } else if (esLimpieza) {
            List<ReservaEstadia> salidas = reservaEstadiaRepository
                    .buscarRecientesConClientePorEstado(
                            EstadoReserva.CHECKED_OUT, PageRequest.of(0, LIMITE_RESERVAS));
            pedidos = List.of();
            salidas.forEach(reserva -> avisos.add(avisoDeReserva(reserva, true)));
            ordenLimpiezaRepository.buscarPorEstadosConHabitacion(
                            List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO))
                    .forEach(orden -> avisos.add(avisoDeLimpieza(orden)));
            limpiezasActivas = ordenLimpiezaRepository.countByEstadoIn(
                    List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO));
        } else if (esRoomService) {
            pedidos = roomServiceService.listarPedidos();
            pedidos.forEach(pedido -> avisos.add(avisoDeComanda(pedido)));
        }

        List<NotificacionEmpleadoDTO> ordenados = avisos.stream()
                .sorted(Comparator.comparing(NotificacionEmpleadoDTO::getFecha,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(LIMITE_AVISOS)
                .toList();

        long comandasActivas = pedidos.stream()
                .map(PedidoResponseDTO::getEstado)
                .filter(estado -> "RECIBIDO".equals(estado) || "EN_PREPARACION".equals(estado))
                .count();

        ResumenNotificacionesDTO resumen = new ResumenNotificacionesDTO(
                reservasNuevas,
                pendientesCheckIn,
                reservasEnCurso,
                comandasActivas,
                limpiezasActivas,
                averiasAbiertas);

        return ResponseEntity.ok(new NotificacionesResponseDTO(resumen, ordenados));
    }

    private boolean tieneRol(Authentication authentication, String rol) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> rol.equals(authority.getAuthority()));
    }

    private NotificacionEmpleadoDTO avisoDeReserva(ReservaEstadia reserva, boolean esLimpieza) {
        String numSuite = reserva.getHabitacion() == null ? null
                : reserva.getHabitacion().getNumHabitacion();
        EstadoReserva estado = reserva.getEstadoReserva();

        String titulo = switch (estado) {
            case PENDIENTE_PAGO -> "Nueva reserva #" + reserva.getId();
            case CONFIRMADA -> "Reserva confirmada #" + reserva.getId();
            case CHECKED_IN -> "Check-in en suite " + (numSuite == null ? "—" : numSuite);
            case CHECKED_OUT -> "Check-out en suite " + (numSuite == null ? "—" : numSuite);
            case CANCELADA -> "Reserva cancelada #" + reserva.getId();
            case EXPIRADA -> "Reserva expirada #" + reserva.getId();
        };
        String tipo = switch (estado) {
            case CHECKED_IN -> "CHECK_IN";
            case CHECKED_OUT -> "CHECKOUT";
            default -> "RESERVA";
        };
        String enlace;
        if (estado == EstadoReserva.CHECKED_OUT) {
            enlace = esLimpieza
                    ? "/empleado/limpieza"
                    : "/empleado/checkout?reserva=" + reserva.getId();
        } else {
            enlace = "/empleado/recepcion?reserva=" + reserva.getId();
            if (numSuite != null) {
                enlace += "&suite=" + numSuite;
            }
        }
        String suite = numSuite == null ? "sin suite" : "suite " + numSuite;
        String detalle = String.format(Locale.ROOT, "%s · %s · %d personas · S/ %s",
                reserva.getTipoHabitacion() == null ? "Suite" : reserva.getTipoHabitacion().getNombreTematico(),
                suite,
                reserva.getCantidadPersonas() == null ? 0 : reserva.getCantidadPersonas(),
                reserva.getMontoTotal() == null ? "0.00"
                        : String.format(Locale.ROOT, "%.2f", reserva.getMontoTotal()));
        LocalDateTime fecha = estado == EstadoReserva.CHECKED_OUT
                && reserva.getFechaCheckOut() != null ? reserva.getFechaCheckOut()
                : reserva.getFechaCheckIn() != null ? reserva.getFechaCheckIn()
                : reserva.getFechaCreacion() != null ? reserva.getFechaCreacion()
                : reserva.getFechaInicio();

        return NotificacionEmpleadoDTO.builder()
                .id("reserva-" + reserva.getId())
                .tipo(tipo)
                .titulo(titulo)
                .detalle(detalle)
                .estado(estado == null ? null : estado.name())
                .fecha(fecha)
                .enlace(enlace)
                .build();
    }

    private NotificacionEmpleadoDTO avisoDeComanda(PedidoResponseDTO pedido) {
        String suite = pedido.getNumHabitacion() == null ? "—" : pedido.getNumHabitacion();
        List<PedidoItemResponseDTO> items = pedido.getItems();
        String contenido;
        if (items == null || items.isEmpty()) {
            contenido = "sin ítems";
        } else if (items.size() > 2) {
            contenido = items.size() + " ítems";
        } else {
            contenido = items.stream()
                    .map(item -> item.getCantidad() + "× " + item.getNombre())
                    .toList().toString();
            contenido = contenido.substring(1, contenido.length() - 1);
        }
        java.math.BigDecimal monto = pedido.getMontoTotal();

        return NotificacionEmpleadoDTO.builder()
                .id("comanda-" + pedido.getCodigo())
                .tipo("COMANDA")
                .titulo("Comanda " + pedido.getCodigo() + " · suite " + suite)
                .detalle(monto == null ? contenido
                        : String.format(Locale.ROOT, "%s · S/ %.2f", contenido, monto))
                .estado(pedido.getEstado())
                .fecha(pedido.getFHPedido() == null ? null
                        : pedido.getFHPedido().toLocalDateTime())
                .enlace("/empleado/roomservice?comanda=" + pedido.getCodigo())
                .build();
    }

    private NotificacionEmpleadoDTO avisoDePago(AgendaNotificacion aviso) {
        boolean esExtension = aviso.titulo != null
                && aviso.titulo.startsWith("Extensión por validar");
        return NotificacionEmpleadoDTO.builder()
                .id((esExtension ? "extension-" : "pago-") + aviso.id)
                .tipo(esExtension ? "EXTENSION" : "PAGO")
                .titulo(aviso.titulo)
                .detalle(aviso.detalle)
                .estado("PENDIENTE_VALIDACION")
                .fecha(aviso.fecha)
                .enlace(aviso.eventoId == null ? "/recepcion/reservas"
                        : "/recepcion/reservas#"
                        + (esExtension ? "extension-" : "reserva-") + aviso.eventoId)
                .build();
    }

    private NotificacionEmpleadoDTO avisoDeLimpieza(OrdenLimpieza orden) {
        String suite = orden.getHabitacion() == null ? "—"
                : orden.getHabitacion().getNumHabitacion();
        boolean enCurso = orden.getEstado() == EstadoOrdenLimpieza.EN_CURSO;
        String titulo = (enCurso ? "Limpieza en curso en suite " : "Limpieza pendiente en suite ")
                + suite;
        String detalle = String.format(Locale.ROOT, "Orden #%d · %s",
                orden.getId(),
                orden.getCreadoPor() == null ? "sin responsable" : "por " + orden.getCreadoPor());

        return NotificacionEmpleadoDTO.builder()
                .id("limpieza-" + orden.getId())
                .tipo("LIMPIEZA")
                .titulo(titulo)
                .detalle(detalle)
                .estado(orden.getEstado() == null ? null : orden.getEstado().name())
                .fecha(enCurso && orden.getFechaInicio() != null
                        ? orden.getFechaInicio() : orden.getFechaCreacion())
                .enlace("/empleado/limpieza?orden=" + orden.getId())
                .build();
    }

    private NotificacionEmpleadoDTO avisoDeAveria(ReporteAveria averia) {
        String suite = averia.getHabitacion() == null ? "—"
                : averia.getHabitacion().getNumHabitacion();
        String detalle = String.format(Locale.ROOT, "%s · %s", averia.getDescripcion(),
                averia.getReportadoPor() == null ? "reportada por empleado"
                        : "por " + averia.getReportadoPor());

        return NotificacionEmpleadoDTO.builder()
                .id("averia-" + averia.getId())
                .tipo("AVERIA")
                .titulo("Avería de " + etiquetaTipo(averia.getTipo()) + " en suite " + suite)
                .detalle(detalle)
                .estado(averia.getEstado() == null ? null : averia.getEstado().name())
                .fecha(averia.getFechaCreacion())
                .enlace("/empleado/averias?inc=" + averia.getId())
                .build();
    }

    private String etiquetaTipo(TipoAveria tipo) {
        if (tipo == null) return "incidencia";
        return switch (tipo) {
            case ELECTRICIDAD -> "electricidad";
            case AGUA -> "agua";
            case MOBILIARIO -> "mobiliario";
            case OTRO -> "otra índole";
        };
    }
}
