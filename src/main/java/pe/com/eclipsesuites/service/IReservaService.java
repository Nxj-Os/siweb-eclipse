package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.request.ReservaRequestDTO;
import pe.com.eclipsesuites.dto.response.ExtensionDisponibilidadResponseDTO;
import pe.com.eclipsesuites.dto.response.ExtensionPendienteRecepcionDTO;
import pe.com.eclipsesuites.dto.response.HorarioHabitacionResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutPendienteResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutDetalleResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.EstadoExtensionReserva;
import pe.com.eclipsesuites.entity.ExtensionEstadia;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;
import pe.com.eclipsesuites.entity.ModalidadTurno;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TarifaHabitacion;
import pe.com.eclipsesuites.entity.TipoHabitacion;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.time.LocalDateTime;
import java.time.LocalDate;

public interface IReservaService {

    List<TipoHabitacion> listarTiposHabitacion();

    List<ModalidadTurno> listarModalidades();

    List<TarifaHabitacion> listarTarifas();

    List<Habitacion> listarHabitacionesPorTipo(Integer tipoHabitacionId);

    Set<Integer> listarHabitacionesDisponibles(Integer tipoHabitacionId,
                                               LocalDateTime inicio,
                                               LocalDateTime fin);

    HorarioHabitacionResponseDTO consultarHorarioHabitacion(
            Integer tipoHabitacionId, Integer habitacionId, LocalDate fecha);

    ReservaEstadia crearReserva(String correoCliente, ReservaRequestDTO request);

    ReservaEstadia simularPagoReserva(String correoCliente, Long reservaId,
                                      MetodoPagoReserva metodoPago);

    ReservaEstadia registrarMetodoPagoReserva(String correoCliente, Long reservaId,
                                              MetodoPagoReserva metodoPago,
                                              String referenciaOperacion);

    List<ReservaEstadia> listarReservasCliente(String correoCliente);

    Optional<ReservaEstadia> buscarReservaCliente(Long id, String correoCliente);

    ReservaEstadia cancelarReservaCliente(Long id, String correoCliente);

    List<ReservaEstadia> listarReservasPendientes();

    ReservaEstadia actualizarEstadoPendiente(Long id, EstadoReserva nuevoEstado);

    ReservaEstadia registrarCheckIn(String tokenQr);

    List<ReservaEstadia> listarReservasPendientesCheckIn();

    List<ReservaEstadia> listarReservasEnCurso();

    /**
     * Estadías en curso listas para salir, con la suite y el huésped ya
     * resueltos para el panel de check-out de recepción.
     */
    List<CheckoutPendienteResponseDTO> listarCheckOutPendientes();

    CheckoutDetalleResponseDTO obtenerDetalleCheckOut(Long reservaId);

    /**
     * Check-out manual desde recepción: cierra la estadía, deja la suite en
     * {@code LIMPIEZA} y genera la orden de limpieza.
     */
    CheckoutResultadoResponseDTO registrarCheckOut(Long reservaId, String usuario);

    /**
     * Check-out de las estadías cuya fecha fin ya venció (job automático).
     * Devuelve la cantidad de check-outs procesados.
     */
    int procesarCheckOutsAutomaticos();

    ExtensionEstadia crearExtension(String correoCliente, Long reservaId, Integer modalidadId);

    ExtensionEstadia crearExtensionPersonalizada(String correoCliente, Long reservaId,
                                                  Integer horasPersonalizadas);

    ExtensionDisponibilidadResponseDTO consultarDisponibilidadExtension(
            String correoCliente, Long reservaId, Integer modalidadId, Integer horasPersonalizadas);

    Optional<ExtensionEstadia> buscarExtensionCliente(Long extensionId, String correoCliente);

    List<ExtensionEstadia> listarExtensionesCliente(Long reservaId, String correoCliente);

    List<ExtensionPendienteRecepcionDTO> listarExtensionesPendientesRecepcion();

    ExtensionEstadia registrarMetodoPagoExtension(String correoCliente, Long extensionId,
                                                  MetodoPagoReserva metodoPago,
                                                  String referenciaOperacion);

    ExtensionEstadia actualizarEstadoExtensionRecepcion(Long reservaId, Long extensionId,
                                                        EstadoExtensionReserva nuevoEstado);
}
