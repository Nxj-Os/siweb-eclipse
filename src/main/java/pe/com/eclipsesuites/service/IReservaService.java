package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.request.ReservaRequestDTO;
import pe.com.eclipsesuites.dto.response.CheckoutPendienteResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.entity.EstadoReserva;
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

public interface IReservaService {

    List<TipoHabitacion> listarTiposHabitacion();

    List<ModalidadTurno> listarModalidades();

    List<TarifaHabitacion> listarTarifas();

    List<Habitacion> listarHabitacionesPorTipo(Integer tipoHabitacionId);

    Set<Integer> listarHabitacionesDisponibles(Integer tipoHabitacionId,
                                               LocalDateTime inicio,
                                               LocalDateTime fin);

    ReservaEstadia crearReserva(String correoCliente, ReservaRequestDTO request);

    ReservaEstadia simularPagoReserva(String correoCliente, Long reservaId,
                                      MetodoPagoReserva metodoPago);

    ReservaEstadia registrarMetodoPagoReserva(String correoCliente, Long reservaId,
                                              MetodoPagoReserva metodoPago);

    List<ReservaEstadia> listarReservasCliente(String correoCliente);

    Optional<ReservaEstadia> buscarReservaCliente(Long id, String correoCliente);

    ReservaEstadia cancelarReservaCliente(Long id, String correoCliente);

    List<ReservaEstadia> listarReservasPendientes();

    ReservaEstadia actualizarEstadoPendiente(Long id, EstadoReserva nuevoEstado);

    ReservaEstadia registrarCheckIn(String tokenQr);

    /**
     * Check-in hecho por el huésped desde su cuenta: valida propiedad y
     * vigencia y deja la suite {@code OCUPADA} en el rack.
     */
    ReservaEstadia registrarCheckInCliente(Long reservaId, String correoCliente);

    List<ReservaEstadia> listarReservasPendientesCheckIn();

    List<ReservaEstadia> listarReservasEnCurso();

    /**
     * Estadías en curso listas para salir, con la suite y el huésped ya
     * resueltos para el panel de check-out de recepción.
     */
    List<CheckoutPendienteResponseDTO> listarCheckOutPendientes();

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

    Optional<ExtensionEstadia> buscarExtensionCliente(Long extensionId, String correoCliente);

    ExtensionEstadia simularPagoExtension(String correoCliente, Long extensionId,
                                          MetodoPagoReserva metodoPago);
}