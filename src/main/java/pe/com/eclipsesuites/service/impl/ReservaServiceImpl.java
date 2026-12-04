package pe.com.eclipsesuites.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.ClienteRepository;
import pe.com.eclipsesuites.dao.AgendaNotificacionRepository;
import pe.com.eclipsesuites.dao.ComprobantePagoRepository;
import pe.com.eclipsesuites.dao.ExtensionEstadiaRepository;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ModalidadTurnoRepository;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dao.ReservaEstadiaRepository;
import pe.com.eclipsesuites.dao.TarifaHabitacionRepository;
import pe.com.eclipsesuites.dao.TransaccionPagoRepository;
import pe.com.eclipsesuites.dao.TipoHabitacionRepository;
import pe.com.eclipsesuites.dto.request.ReservaRequestDTO;
import pe.com.eclipsesuites.dto.response.CheckoutPendienteResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutDetalleResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.dto.response.ExtensionDisponibilidadResponseDTO;
import pe.com.eclipsesuites.dto.response.ExtensionPendienteRecepcionDTO;
import pe.com.eclipsesuites.dto.response.HorarioHabitacionResponseDTO;
import pe.com.eclipsesuites.entity.Cliente;
import pe.com.eclipsesuites.entity.AgendaNotificacion;
import pe.com.eclipsesuites.entity.ComprobantePago;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoExtensionReserva;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.ExtensionEstadia;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;
import pe.com.eclipsesuites.entity.ModalidadTurno;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TarifaHabitacion;
import pe.com.eclipsesuites.entity.TransaccionPago;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.IReservaService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservaServiceImpl implements IReservaService {

    private static final List<EstadoReserva> ESTADOS_QUE_OCUPAN_HABITACION =
            List.of(EstadoReserva.CONFIRMADA, EstadoReserva.CHECKED_IN);
    private static final List<EstadoExtensionReserva> ESTADOS_EXTENSION_PENDIENTES =
            List.of(EstadoExtensionReserva.PENDIENTE_PAGO,
                    EstadoExtensionReserva.PENDIENTE_VALIDACION);
    private static final List<EstadoAveria> ESTADOS_AVERIA_ABIERTOS =
            List.of(EstadoAveria.PENDIENTE, EstadoAveria.EN_PROCESO);
    private static final int MINUTOS_PARA_PAGAR = 5;
    private static final int MAX_HORAS_PERSONALIZADAS = 72;
    private static final int HORAS_TARIFA_ESTANDAR = 4;

    private final ClienteRepository clienteRepository;
    private final AgendaNotificacionRepository agendaNotificacionRepository;
    private final TipoHabitacionRepository tipoHabitacionRepository;
    private final ModalidadTurnoRepository modalidadTurnoRepository;
    private final HabitacionRepository habitacionRepository;
    private final TarifaHabitacionRepository tarifaHabitacionRepository;
    private final ReservaEstadiaRepository reservaEstadiaRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;
    private final TransaccionPagoRepository transaccionPagoRepository;
    private final ExtensionEstadiaRepository extensionEstadiaRepository;
    private final OrdenLimpiezaRepository ordenLimpiezaRepository;
    private final ReporteAveriaRepository reporteAveriaRepository;

    @Value("${app.demo-mode:false}")
    private boolean demoMode;

    @Value("${app.pagos.simulacion:false}")
    private boolean pagosSimulacion;

    /**
     * Actívalo solo si se desea omitir el checkout y confirmar la reserva al crearla.
     */
    @Value("${app.reserva.pago-directo:false}")
    private boolean pagoDirecto;

    @Override
    @Transactional(readOnly = true)
    public List<TipoHabitacion> listarTiposHabitacion() {
        return tipoHabitacionRepository.findAllByCodTipoNot("SUITE-DEMO");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModalidadTurno> listarModalidades() {
        return modalidadTurnoRepository.findAll().stream()
                .sorted(Comparator.comparing(ModalidadTurno::getDuracionHoras))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TarifaHabitacion> listarTarifas() {
        return tarifaHabitacionRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Habitacion> listarHabitacionesPorTipo(Integer tipoHabitacionId) {
        if (!tipoHabitacionRepository.existsById(tipoHabitacionId)) {
            throw new IllegalArgumentException("La suite seleccionada no existe.");
        }
        return habitacionRepository.findByTipoHabitacionId(tipoHabitacionId).stream()
                .sorted(Comparator.comparing(Habitacion::getNumHabitacion))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Integer> listarHabitacionesDisponibles(Integer tipoHabitacionId,
                                                       LocalDateTime inicio,
                                                       LocalDateTime fin) {
        return listarHabitacionesPorTipo(tipoHabitacionId).stream()
                .filter(habitacion -> estaDisponible(habitacion, inicio, fin))
                .map(Habitacion::getId)
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public HorarioHabitacionResponseDTO consultarHorarioHabitacion(
            Integer tipoHabitacionId, Integer habitacionId, LocalDate fecha) {
        Habitacion habitacion = habitacionRepository.findById(habitacionId)
                .orElseThrow(() -> new IllegalArgumentException("La habitación seleccionada no existe."));
        if (habitacion.getTipoHabitacion() == null
                || !habitacion.getTipoHabitacion().getId().equals(tipoHabitacionId)) {
            throw new IllegalArgumentException("La habitación no pertenece a la suite seleccionada.");
        }

        LocalDateTime inicioDia = fecha.atStartOfDay();
        LocalDateTime finDia = inicioDia.plusDays(1);
        OffsetDateTime ahora = OffsetDateTime.now();
        List<ReservaEstadia> reservas = reservaEstadiaRepository
                .buscarOcupacionClientePorHabitacion(habitacionId,
                        ESTADOS_QUE_OCUPAN_HABITACION, EstadoReserva.PENDIENTE_PAGO,
                        inicioDia, finDia, ahora);
        List<ExtensionEstadia> extensiones = extensionEstadiaRepository
                .buscarExtensionesPendientesDeHabitacion(habitacionId, inicioDia, finDia,
                        ESTADOS_EXTENSION_PENDIENTES, ahora);
        boolean averiaAbierta = tieneAveriaAbierta(habitacionId);
        boolean estadoRackBloqueado = !estadoRackPermiteReserva(habitacion)
                || averiaAbierta;
        String estadoBloqueo = averiaAbierta
                || "AVERIA".equalsIgnoreCase(habitacion.getEstadoRack()) ? "AVERIA"
                : "LIMPIEZA".equalsIgnoreCase(habitacion.getEstadoRack())
                        ? "LIMPIEZA" : "NO_DISPONIBLE";
        LocalDateTime ahoraLocal = LocalDateTime.now();
        List<HorarioHabitacionResponseDTO.FranjaHoraria> horas = new ArrayList<>(24);
        for (int hora = 0; hora < 24; hora++) {
            LocalDateTime inicioHora = fecha.atTime(hora, 0);
            LocalDateTime finHora = inicioHora.plusHours(1);
            boolean ocupada = reservas.stream().anyMatch(reserva ->
                    reserva.getFechaInicio().isBefore(finHora)
                            && reserva.getFechaFin().isAfter(inicioHora))
                    || extensiones.stream().anyMatch(extension ->
                    extension.getFechaInicio().isBefore(finHora)
                            && extension.getFechaFin().isAfter(inicioHora));
            String estado = inicioHora.isBefore(ahoraLocal) ? "PASADA"
                    : estadoRackBloqueado ? estadoBloqueo
                    : ocupada ? "OCUPADA" : "DISPONIBLE";
            horas.add(new HorarioHabitacionResponseDTO.FranjaHoraria(hora, estado));
        }
        return new HorarioHabitacionResponseDTO(
                habitacion.getId(), habitacion.getNumHabitacion(), fecha, horas);
    }

    @Override
    @Transactional
    public ReservaEstadia crearReserva(String correoCliente, ReservaRequestDTO request) {
        var cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(correoCliente)
                .orElseThrow(() -> new IllegalStateException("No se encontró el cliente de la sesión."));
        TipoHabitacion tipo = tipoHabitacionRepository.findById(request.getTipoHabitacionId())
                .orElseThrow(() -> new IllegalArgumentException("La suite seleccionada no existe."));
        LocalDateTime inicio = calcularInicio(request.getFechaReserva(), request.getHoraInicio());
        validarFechaFutura(inicio);
        ModalidadTurno modalidad;
        BigDecimal duracionHoras;
        BigDecimal montoTotal;
        TarifaHabitacion tarifa;
        if (request.isDuracionPersonalizada()) {
            validarHorasPersonalizadas(request.getHorasPersonalizadas());
            modalidad = buscarModalidadEstandar4Horas();
            duracionHoras = BigDecimal.valueOf(request.getHorasPersonalizadas());
            tarifa = buscarTarifa(tipo.getId(), modalidad.getId(), inicio.toLocalDate());
            montoTotal = calcularPrecioPersonalizado(tarifa, duracionHoras);
        } else {
            if (request.getModalidadId() == null) {
                throw new IllegalArgumentException("Selecciona una duración para la reserva.");
            }
            modalidad = modalidadTurnoRepository.findById(request.getModalidadId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "La duración seleccionada no existe."));
            duracionHoras = modalidad.getDuracionHoras();
            tarifa = buscarTarifa(tipo.getId(), modalidad.getId(), inicio.toLocalDate());
            montoTotal = tarifa.getPrecioEstadiaBase();
        }
        Habitacion habitacion = habitacionRepository.findByIdForUpdate(request.getHabitacionId())
                .orElseThrow(() -> new IllegalArgumentException("La habitación seleccionada no existe."));

        if (!tipo.getId().equals(habitacion.getTipoHabitacion().getId())) {
            throw new IllegalArgumentException("La habitación no pertenece a la suite seleccionada.");
        }
        validarCapacidad(tipo, request.getCantidadPersonas());
        LocalDateTime fin = calcularFin(inicio, duracionHoras);
        validarDisponibilidad(habitacion, inicio, fin);

        ReservaEstadia reserva = ReservaEstadia.builder()
                .cliente(cliente)
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .modalidadTurno(modalidad)
                .duracionHoras(duracionHoras)
                .fechaInicio(inicio)
                .fechaFin(fin)
                .cantidadPersonas(request.getCantidadPersonas())
                .montoTotal(montoTotal)
                .metodoPago(MetodoPagoReserva.EFECTIVO)
                .estadoReserva(pagoDirecto ? EstadoReserva.CONFIRMADA
                        : EstadoReserva.PENDIENTE_PAGO)
                .fechaCreacion(LocalDateTime.now())
                .fechaPago(pagoDirecto ? LocalDateTime.now() : null)
                .tokenQr(pagoDirecto ? UUID.randomUUID().toString() : null)
                .reservaTemporalHasta(pagoDirecto ? null
                        : OffsetDateTime.now().plusMinutes(MINUTOS_PARA_PAGAR))
                .build();
        return reservaEstadiaRepository.save(reserva);
    }

    @Override
    @Transactional
    public ReservaEstadia simularPagoReserva(String correoCliente, Long reservaId,
                                             MetodoPagoReserva metodoPago) {
        if (!demoMode && !pagosSimulacion) {
            throw new IllegalStateException("La simulación de pagos está deshabilitada.");
        }
        if (metodoPago == null || !Set.of(MetodoPagoReserva.TARJETA, MetodoPagoReserva.YAPE,
                MetodoPagoReserva.EFECTIVO).contains(metodoPago)) {
            throw new IllegalArgumentException("El método de pago simulado no es válido.");
        }
        ReservaEstadia reserva = buscarReservaPropia(reservaId, correoCliente);
        validarReservaPendienteDePago(reserva);
        ReservaEstadia pagada = confirmarPago(reserva, metodoPago);
        registrarPagoSimulado(pagada, metodoPago);
        return pagada;
    }

    @Override
    @Transactional
    public ReservaEstadia registrarMetodoPagoReserva(String correoCliente, Long reservaId,
                                                      MetodoPagoReserva metodoPago,
                                                      String referenciaOperacion) {
        if (metodoPago == null || !Set.of(MetodoPagoReserva.TARJETA, MetodoPagoReserva.YAPE,
                MetodoPagoReserva.EFECTIVO).contains(metodoPago)) {
            throw new IllegalArgumentException("El método de pago no es válido.");
        }
        if (metodoPago == MetodoPagoReserva.YAPE
                && (referenciaOperacion == null
                || !referenciaOperacion.matches("\\d{6}"))) {
            throw new IllegalArgumentException(
                    "El código de aprobación de Yape debe tener exactamente 6 dígitos.");
        }
        ReservaEstadia reserva = buscarReservaPropia(reservaId, correoCliente);
        validarReservaPendienteDePago(reserva);
        String titulo = "Pago por validar · Reserva #" + reservaId;
        var avisoExistente = agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                reservaId, "RECEPCION", titulo);
        if (avisoExistente.isEmpty()) {
            reserva.setReservaTemporalHasta(OffsetDateTime.now().plusMinutes(MINUTOS_PARA_PAGAR));
        }
        reserva.setMetodoPago(metodoPago);
        ReservaEstadia guardada = reservaEstadiaRepository.save(reserva);

        AgendaNotificacion aviso = avisoExistente.orElseGet(AgendaNotificacion::new);
        aviso.titulo = titulo;
        aviso.detalle = detallePagoPorValidar(guardada, metodoPago, referenciaOperacion);
        aviso.eventoId = reservaId;
        aviso.destinatario = "RECEPCION";
        aviso.fecha = LocalDateTime.now();
        aviso.leida = false;
        agendaNotificacionRepository.save(aviso);
        return guardada;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservaEstadia> listarReservasCliente(String correoCliente) {
        return reservaEstadiaRepository
                .findByClienteCorreoElectronicoIgnoreCaseOrderByFechaCreacionDesc(correoCliente);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReservaEstadia> buscarReservaCliente(Long id, String correoCliente) {
        return reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(id, correoCliente);
    }

    @Override
    @Transactional
    public ReservaEstadia cancelarReservaCliente(Long id, String correoCliente) {
        ReservaEstadia reserva = buscarReservaPropia(id, correoCliente);
        validarReservaPendienteDePago(reserva);
        reserva.setEstadoReserva(EstadoReserva.CANCELADA);
        liberarSuite(reserva);
        return reservaEstadiaRepository.save(reserva);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservaEstadia> listarReservasPendientes() {
        return reservaEstadiaRepository.findByEstadoReservaOrderByFechaCreacionAsc(
                EstadoReserva.PENDIENTE_PAGO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservaEstadia> listarReservasPendientesCheckIn() {
        return reservaEstadiaRepository.findByEstadoReservaOrderByFechaCreacionAsc(
                EstadoReserva.CONFIRMADA);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservaEstadia> listarReservasEnCurso() {
        return reservaEstadiaRepository.findByEstadoReservaOrderByFechaCreacionAsc(
                EstadoReserva.CHECKED_IN);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CheckoutPendienteResponseDTO> listarCheckOutPendientes() {
        LocalDateTime ahora = LocalDateTime.now();
        return reservaEstadiaRepository.buscarPorEstadoConDetalle(EstadoReserva.CHECKED_IN)
                .stream()
                .map(reserva -> CheckoutPendienteResponseDTO.builder()
                        .reservaId(reserva.getId())
                        .suite(reserva.getHabitacion() == null
                                ? "Sin asignar" : reserva.getHabitacion().getNumHabitacion())
                        .huesped(nombreCompleto(reserva.getCliente()))
                        .tipo(reserva.getTipoHabitacion() == null
                                ? "—" : reserva.getTipoHabitacion().getNombreTematico())
                        .fechaInicio(reserva.getFechaInicio())
                        .fechaFin(reserva.getFechaFin())
                        .vencida(reserva.getFechaFin() != null
                                && !reserva.getFechaFin().isAfter(ahora))
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutDetalleResponseDTO obtenerDetalleCheckOut(Long reservaId) {
        ReservaEstadia reserva = reservaEstadiaRepository.findById(reservaId)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró esa reserva."));
        EstadoReserva estado = reserva.getEstadoReserva();
        LocalDateTime ahora = LocalDateTime.now();
        return CheckoutDetalleResponseDTO.builder()
                .reservaId(reserva.getId())
                .suite(reserva.getHabitacion() == null
                        ? "Sin asignar" : reserva.getHabitacion().getNumHabitacion())
                .huesped(nombreCompleto(reserva.getCliente()))
                .tipo(reserva.getTipoHabitacion() == null
                        ? "—" : reserva.getTipoHabitacion().getNombreTematico())
                .fechaInicio(reserva.getFechaInicio())
                .fechaFin(reserva.getFechaFin())
                .fechaCheckOut(reserva.getFechaCheckOut())
                .estadoReserva(estado == null ? null : estado.name())
                .vencida(reserva.getFechaFin() != null
                        && !reserva.getFechaFin().isAfter(ahora))
                .puedeProcesar(estado == EstadoReserva.CHECKED_IN)
                .build();
    }

    @Override
    @Transactional
    public CheckoutResultadoResponseDTO registrarCheckOut(Long reservaId, String usuario) {
        ReservaEstadia reserva = reservaEstadiaRepository.findById(reservaId)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró esa reserva."));
        if (reserva.getEstadoReserva() != EstadoReserva.CHECKED_IN) {
            throw new IllegalStateException(
                    "Solo se puede hacer check-out de una estadía en curso.");
        }
        return ejecutarCheckOut(reserva, usuario);
    }

    @Override
    @Transactional
    public int procesarCheckOutsAutomaticos() {
        List<ReservaEstadia> vencidas = reservaEstadiaRepository.buscarEnCursoVencidas(
                EstadoReserva.CHECKED_IN, LocalDateTime.now());
        for (ReservaEstadia reserva : vencidas) {
            if (extensionEstadiaRepository.existeExtensionPendienteVigente(
                    reserva.getId(), ESTADOS_EXTENSION_PENDIENTES, OffsetDateTime.now())) {
                continue;
            }
            ejecutarCheckOut(reserva, "sistema");
        }
        return vencidas.size();
    }

    /**
     * Núcleo del check-out (manual y automático): cierra la estadía, libera
     * el QR de room service, deja la suite en {@code LIMPIEZA} del rack y
     * crea la orden de limpieza pendiente.
     */
    private CheckoutResultadoResponseDTO ejecutarCheckOut(ReservaEstadia reserva, String usuario) {
        LocalDateTime ahora = LocalDateTime.now();
        Habitacion habitacion = reserva.getHabitacion();
        String suite = habitacion == null ? "Sin asignar" : habitacion.getNumHabitacion();

        reserva.setEstadoReserva(EstadoReserva.CHECKED_OUT);
        reserva.setFechaCheckOut(ahora);

        if (habitacion != null) {
            if (esEstadoRackOcupado(habitacion.getEstadoRack())) {
                habitacion.setEstadoRack(tieneAveriaAbierta(habitacion.getId())
                        ? "AVERIA" : "LIMPIEZA");
            }
            if (habitacion.getTokenQrDinamico() != null
                    && habitacion.getTokenQrDinamico().equals(reserva.getTokenQr())) {
                habitacion.setFechaExpiracionToken(OffsetDateTime.now().minusSeconds(1));
            }
            ordenLimpiezaRepository.save(OrdenLimpieza.builder()
                    .habitacion(habitacion)
                    .reserva(reserva)
                    .estado(EstadoOrdenLimpieza.PENDIENTE)
                    .fechaCreacion(ahora)
                    .creadoPor(usuario)
                    .build());
        }
        reservaEstadiaRepository.save(reserva);

        return CheckoutResultadoResponseDTO.builder()
                .reservaId(reserva.getId())
                .suite(suite)
                .estado(reserva.getEstadoReserva().getEtiqueta())
                .fechaCheckOut(ahora)
                .build();
    }

    private String nombreCompleto(Cliente cliente) {
        if (cliente == null) {
            return "Sin huésped";
        }
        String nombre = cliente.getNombre() == null ? "" : cliente.getNombre().trim();
        String apellido = cliente.getApellido() == null ? "" : cliente.getApellido().trim();
        String completo = (nombre + " " + apellido).trim();
        return completo.isEmpty() ? "Sin huésped" : completo;
    }

    private String detallePagoPorValidar(ReservaEstadia reserva, MetodoPagoReserva metodoPago,
                                         String referenciaOperacion) {
        String cliente = nombreCompleto(reserva.getCliente());
        String suite = reserva.getHabitacion() == null
                ? "sin habitación" : "habitación " + reserva.getHabitacion().getNumHabitacion();
        String detalleMetodo = switch (metodoPago) {
            case TARJETA -> "solicita pagar con tarjeta; validar en recepción";
            case YAPE -> "reporta un pago por Yape; verificar antes de confirmar";
            case EFECTIVO -> "se acercará a recepción para pagar en efectivo";
            default -> throw new IllegalArgumentException("El método de pago no es válido.");
        };
        String detalle = String.format(java.util.Locale.ROOT, "%s · %s · %s · S/ %.2f",
                cliente, detalleMetodo, suite, reserva.getMontoTotal());
        return metodoPago == MetodoPagoReserva.YAPE
                ? detalle + " · Código de aprobación reportado: " + referenciaOperacion
                : detalle;
    }

    @Override
    @Transactional
    public ReservaEstadia actualizarEstadoPendiente(Long id, EstadoReserva nuevoEstado) {
        if (nuevoEstado != EstadoReserva.CONFIRMADA && nuevoEstado != EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("El estado solicitado no es válido.");
        }
        ReservaEstadia reserva = reservaEstadiaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró esa reserva."));
        validarReservaPendienteDePago(reserva);
        if (nuevoEstado == EstadoReserva.CANCELADA) {
            reserva.setEstadoReserva(EstadoReserva.CANCELADA);
            liberarSuite(reserva);
            cerrarAvisoPago(id);
            return reservaEstadiaRepository.save(reserva);
        }
        if (reserva.getFechaInicio().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("El horario de esta reserva ya comenzó.");
        }
        ReservaEstadia confirmada = confirmarPago(reserva, reserva.getMetodoPago());
        cerrarAvisoPago(id);
        return confirmada;
    }

    private void cerrarAvisoPago(Long reservaId) {
        String titulo = "Pago por validar · Reserva #" + reservaId;
        agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                reservaId, "RECEPCION", titulo).ifPresent(aviso -> {
                    aviso.destinatario = "ARCHIVADO";
                    agendaNotificacionRepository.save(aviso);
                });
    }

    @Override
    @Transactional
    public ReservaEstadia registrarCheckIn(String tokenQr) {
        ReservaEstadia reserva = reservaEstadiaRepository.findByTokenQr(tokenQr)
                .orElseThrow(() -> new IllegalArgumentException("El código QR no es válido."));
        if (reserva.getEstadoReserva() != EstadoReserva.CONFIRMADA) {
            throw new IllegalStateException("El QR ya fue usado o la reserva no está confirmada.");
        }
        LocalDateTime ahora = LocalDateTime.now();
        // Check-in anticipado: recepción puede registrarlo mientras la estadía
        // esté vigente, aunque la hora de ingreso aún no haya llegado.
        if (reserva.getFechaFin() != null && !ahora.isBefore(reserva.getFechaFin())) {
            throw new IllegalStateException("La estadía de esta reserva ya terminó; no se puede hacer check-in.");
        }
        Habitacion habitacion = reserva.getHabitacion();
        if (habitacion != null && (tieneAveriaAbierta(habitacion.getId())
                || estadoEnMantenimiento(habitacion.getEstadoRack()))) {
            throw new IllegalStateException(
                    "La habitación está bloqueada por limpieza o avería y no puede recibir check-in.");
        }
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        reserva.setFechaCheckIn(ahora);
        marcarSuiteOcupada(reserva);
        return reservaEstadiaRepository.save(reserva);
    }

    @Override
    @Transactional
    public ExtensionEstadia crearExtension(String correoCliente, Long reservaId,
                                            Integer modalidadId) {
        return crearExtension(correoCliente, reservaId, modalidadId, null);
    }

    @Override
    @Transactional
    public ExtensionEstadia crearExtensionPersonalizada(String correoCliente, Long reservaId,
                                                         Integer horasPersonalizadas) {
        return crearExtension(correoCliente, reservaId, null, horasPersonalizadas);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtensionDisponibilidadResponseDTO consultarDisponibilidadExtension(
            String correoCliente, Long reservaId, Integer modalidadId,
            Integer horasPersonalizadas) {
        ReservaEstadia reserva = buscarReservaPropia(reservaId, correoCliente);
        ExtensionCalculo calculo = calcularExtension(reserva, modalidadId, horasPersonalizadas);
        boolean disponible = habitacionDisponibleParaExtension(reserva.getHabitacion(), reserva,
                calculo.fechaInicio(), calculo.fechaFin());
        return new ExtensionDisponibilidadResponseDTO(disponible, calculo.fechaInicio(),
                calculo.fechaFin(), calculo.montoTotal(),
                disponible ? "La habitación está libre para este horario."
                        : "La habitación ya está reservada en ese horario. Prueba una duración menor.");
    }

    private ExtensionEstadia crearExtension(String correoCliente, Long reservaId,
                                             Integer modalidadId, Integer horasPersonalizadas) {
        ReservaEstadia reserva = buscarReservaPropia(reservaId, correoCliente);
        ExtensionCalculo calculo = calcularExtension(reserva, modalidadId, horasPersonalizadas);
        Habitacion habitacion = habitacionRepository.findByIdForUpdate(reserva.getHabitacion().getId())
                .orElseThrow(() -> new IllegalStateException("La habitación de la reserva ya no existe."));
        if (!habitacionDisponibleParaExtension(habitacion, reserva,
                calculo.fechaInicio(), calculo.fechaFin())) {
            throw new IllegalStateException("La habitación ya está reservada después de tu horario.");
        }

        ExtensionEstadia extension = ExtensionEstadia.builder()
                .reserva(reserva)
                .modalidadTurno(calculo.modalidad())
                .duracionHoras(calculo.duracionHoras())
                .fechaInicio(calculo.fechaInicio())
                .fechaFin(calculo.fechaFin())
                .montoTotal(calculo.montoTotal())
                .metodoPago(MetodoPagoReserva.EFECTIVO)
                .estado(EstadoExtensionReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(MINUTOS_PARA_PAGAR))
                .fechaCreacion(LocalDateTime.now())
                .build();
        if (pagoDirecto) {
            aplicarExtension(extension, reserva, habitacion, MetodoPagoReserva.EFECTIVO);
        }
        return extensionEstadiaRepository.save(extension);
    }

    private ExtensionCalculo calcularExtension(ReservaEstadia reserva, Integer modalidadId,
                                                Integer horasPersonalizadas) {
        if ((modalidadId == null) == (horasPersonalizadas == null)) {
            throw new IllegalArgumentException("Selecciona una duración válida.");
        }
        if (reserva.getEstadoReserva() != EstadoReserva.CHECKED_IN) {
            throw new IllegalStateException("Solo puedes pedir tiempo extra después del check-in.");
        }
        if (reserva.getFechaFin() == null || reserva.getFechaFin().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("La estadía ya terminó y no se puede ampliar.");
        }
        if (reserva.getHabitacion() == null || reserva.getTipoHabitacion() == null) {
            throw new IllegalStateException("La reserva no tiene una habitación disponible para ampliar.");
        }

        LocalDateTime inicio = reserva.getFechaFin();
        ModalidadTurno modalidad;
        BigDecimal duracionHoras;
        BigDecimal montoTotal;
        if (horasPersonalizadas != null) {
            validarHorasPersonalizadas(horasPersonalizadas);
            ModalidadTurno modalidadTarifa = buscarModalidadEstandar4Horas();
            TarifaHabitacion tarifa = buscarTarifa(
                    reserva.getTipoHabitacion().getId(), modalidadTarifa.getId(),
                    inicio.toLocalDate());
            modalidad = modalidadTarifa;
            duracionHoras = BigDecimal.valueOf(horasPersonalizadas);
            montoTotal = calcularPrecioPersonalizado(tarifa, duracionHoras);
        } else {
            modalidad = modalidadTurnoRepository.findById(modalidadId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "La duración seleccionada no existe."));
            TarifaHabitacion tarifa = buscarTarifa(
                    reserva.getTipoHabitacion().getId(), modalidad.getId(), inicio.toLocalDate());
            duracionHoras = modalidad.getDuracionHoras();
            montoTotal = tarifa.getPrecioEstadiaBase();
        }
        LocalDateTime fin = calcularFin(inicio, duracionHoras);
        return new ExtensionCalculo(modalidad, duracionHoras, montoTotal, inicio, fin);
    }

    private void validarHorasPersonalizadas(Integer horas) {
        if (horas == null || horas < 1 || horas > MAX_HORAS_PERSONALIZADAS) {
            throw new IllegalArgumentException(
                    "Elige una duración personalizada entre 1 y 72 horas.");
        }
    }

    private ModalidadTurno buscarModalidadEstandar4Horas() {
        return modalidadTurnoRepository.findAll().stream()
                .filter(item -> item.getDuracionHoras() != null
                        && item.getDuracionHoras()
                        .compareTo(BigDecimal.valueOf(HORAS_TARIFA_ESTANDAR)) == 0)
                .min(Comparator.comparing(ModalidadTurno::getId))
                .orElseThrow(() -> new IllegalStateException(
                        "No está configurada la tarifa estándar de 4 horas."));
    }

    private BigDecimal calcularPrecioPersonalizado(TarifaHabitacion tarifa,
                                                   BigDecimal duracionHoras) {
        return tarifa.getPrecioEstadiaBase().multiply(duracionHoras)
                .divide(BigDecimal.valueOf(HORAS_TARIFA_ESTANDAR), 2, RoundingMode.HALF_UP);
    }

    private LocalDateTime calcularFin(LocalDateTime inicio, BigDecimal duracionHoras) {
        if (duracionHoras == null || duracionHoras.signum() <= 0) {
            throw new IllegalStateException("La duración seleccionada no es válida.");
        }
        int minutos = duracionHoras.multiply(BigDecimal.valueOf(60)).intValueExact();
        return inicio.plusMinutes(minutos);
    }

    private record ExtensionCalculo(ModalidadTurno modalidad, BigDecimal duracionHoras,
                                    BigDecimal montoTotal, LocalDateTime fechaInicio,
                                    LocalDateTime fechaFin) {
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExtensionEstadia> buscarExtensionCliente(Long extensionId,
                                                              String correoCliente) {
        return extensionEstadiaRepository
                .findByIdAndReservaClienteCorreoElectronicoIgnoreCase(extensionId, correoCliente);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExtensionEstadia> listarExtensionesCliente(Long reservaId, String correoCliente) {
        return extensionEstadiaRepository.buscarPorReservaYCliente(reservaId, correoCliente);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExtensionPendienteRecepcionDTO> listarExtensionesPendientesRecepcion() {
        return extensionEstadiaRepository
                .buscarPendientesParaRecepcion(EstadoExtensionReserva.PENDIENTE_VALIDACION)
                .stream()
                .map(extension -> {
                    String detalle = agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                                    extension.getId(), "RECEPCION", tituloPagoExtension(extension))
                            .map(aviso -> aviso.detalle)
                            .orElseGet(() -> detallePagoExtension(extension, null));
                    return new ExtensionPendienteRecepcionDTO(extension, detalle);
                })
                .toList();
    }

    @Override
    @Transactional
    public ExtensionEstadia registrarMetodoPagoExtension(String correoCliente, Long extensionId,
                                                        MetodoPagoReserva metodoPago,
                                                        String referenciaOperacion) {
        validarMetodoPagoExtension(metodoPago, referenciaOperacion);
        ExtensionEstadia extension = extensionEstadiaRepository
                .findByIdAndReservaClienteCorreoElectronicoIgnoreCase(extensionId, correoCliente)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró la ampliación."));
        validarExtensionPendienteDePago(extension);
        ReservaEstadia reserva = extension.getReserva();
        validarReservaEnCursoParaExtension(reserva);
        Habitacion habitacion = habitacionRepository.findByIdForUpdate(reserva.getHabitacion().getId())
                .orElseThrow(() -> new IllegalStateException("La habitación de la reserva ya no existe."));
        if (!habitacionDisponibleParaExtension(habitacion, reserva,
                extension.getFechaInicio(), extension.getFechaFin(), extension.getId())) {
            throw new IllegalStateException("La habitación ya está reservada después de tu horario.");
        }

        extension.setMetodoPago(metodoPago);
        extension.setEstado(EstadoExtensionReserva.PENDIENTE_VALIDACION);
        extension.setReservaTemporalHasta(OffsetDateTime.now().plusMinutes(MINUTOS_PARA_PAGAR));
        ExtensionEstadia guardada = extensionEstadiaRepository.save(extension);

        AgendaNotificacion aviso = agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                        extensionId, "RECEPCION", tituloPagoExtension(extension))
                .orElseGet(AgendaNotificacion::new);
        aviso.titulo = tituloPagoExtension(extension);
        aviso.detalle = detallePagoExtension(extension, referenciaOperacion);
        aviso.eventoId = extensionId;
        aviso.destinatario = "RECEPCION";
        aviso.fecha = LocalDateTime.now();
        aviso.leida = false;
        agendaNotificacionRepository.save(aviso);
        return guardada;
    }

    @Override
    @Transactional
    public ExtensionEstadia actualizarEstadoExtensionRecepcion(Long reservaId, Long extensionId,
                                                               EstadoExtensionReserva nuevoEstado) {
        if (nuevoEstado != EstadoExtensionReserva.CONFIRMADA
                && nuevoEstado != EstadoExtensionReserva.CANCELADA) {
            throw new IllegalArgumentException("El estado solicitado para la ampliación no es válido.");
        }
        ExtensionEstadia extension = extensionEstadiaRepository.findById(extensionId)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró la ampliación."));
        if (!Objects.equals(extension.getReserva().getId(), reservaId)) {
            throw new IllegalArgumentException("La ampliación no corresponde a esa reserva.");
        }
        if (extension.getEstado() != EstadoExtensionReserva.PENDIENTE_VALIDACION) {
            throw new IllegalStateException("La ampliación ya no está pendiente de validación.");
        }

        if (nuevoEstado == EstadoExtensionReserva.CANCELADA) {
            extension.setEstado(EstadoExtensionReserva.CANCELADA);
            extension.setReservaTemporalHasta(OffsetDateTime.now().minusSeconds(1));
            ExtensionEstadia cancelada = extensionEstadiaRepository.save(extension);
            cerrarAvisoPagoExtension(extension);
            return cancelada;
        }

        validarExtensionPendienteDeValidacion(extension);
        ReservaEstadia reserva = extension.getReserva();
        validarReservaEnCursoParaExtension(reserva);
        Habitacion habitacion = habitacionRepository.findByIdForUpdate(reserva.getHabitacion().getId())
                .orElseThrow(() -> new IllegalStateException("La habitación de la reserva ya no existe."));
        if (!habitacionDisponibleParaExtension(habitacion, reserva,
                extension.getFechaInicio(), extension.getFechaFin(), extension.getId())) {
            throw new IllegalStateException("La habitación ya está reservada después de tu horario.");
        }

        aplicarExtension(extension, reserva, habitacion, extension.getMetodoPago());
        ExtensionEstadia confirmada = extensionEstadiaRepository.save(extension);
        cerrarAvisoPagoExtension(extension);
        return confirmada;
    }

    private void validarMetodoPagoExtension(MetodoPagoReserva metodoPago, String referenciaOperacion) {
        if (metodoPago == null || !Set.of(MetodoPagoReserva.TARJETA, MetodoPagoReserva.YAPE,
                MetodoPagoReserva.EFECTIVO).contains(metodoPago)) {
            throw new IllegalArgumentException("El método de pago no es válido.");
        }
        if (metodoPago == MetodoPagoReserva.YAPE
                && (referenciaOperacion == null || !referenciaOperacion.matches("\\d{6}"))) {
            throw new IllegalArgumentException(
                    "El código de aprobación de Yape debe tener exactamente 6 dígitos.");
        }
    }

    private void validarReservaEnCursoParaExtension(ReservaEstadia reserva) {
        if (reserva.getEstadoReserva() != EstadoReserva.CHECKED_IN) {
            throw new IllegalStateException("La estadía ya no está habilitada para ampliaciones.");
        }
    }

    private String tituloPagoExtension(ExtensionEstadia extension) {
        return "Extensión por validar · Reserva #" + extension.getReserva().getId()
                + " · Extensión #" + extension.getId();
    }

    private String detallePagoExtension(ExtensionEstadia extension, String referenciaOperacion) {
        ReservaEstadia reserva = extension.getReserva();
        String cliente = nombreCompleto(reserva.getCliente());
        String habitacion = reserva.getHabitacion() == null ? "sin habitación"
                : "habitación " + reserva.getHabitacion().getNumHabitacion();
        String metodo = switch (extension.getMetodoPago()) {
            case TARJETA -> "solicita pagar con tarjeta; validar en recepción";
            case YAPE -> "reporta un pago por Yape; verificar antes de ampliar";
            case EFECTIVO -> "se acercará a recepción para pagar en efectivo";
            default -> "método de pago no válido";
        };
        String detalle = String.format(java.util.Locale.ROOT,
                "%s · Reserva #%d · %s · %s horas adicionales · %s · S/ %.2f",
                cliente, reserva.getId(), habitacion,
                extension.getDuracionHoras().stripTrailingZeros().toPlainString(),
                metodo, extension.getMontoTotal());
        return extension.getMetodoPago() == MetodoPagoReserva.YAPE
                && referenciaOperacion != null
                ? detalle + " · Código de aprobación reportado: " + referenciaOperacion
                : detalle;
    }

    private void cerrarAvisoPagoExtension(ExtensionEstadia extension) {
        agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                extension.getId(), "RECEPCION", tituloPagoExtension(extension)).ifPresent(aviso -> {
                    aviso.destinatario = "ARCHIVADO";
                    agendaNotificacionRepository.save(aviso);
                });
    }

    private void aplicarExtension(ExtensionEstadia extension, ReservaEstadia reserva,
                                  Habitacion habitacion, MetodoPagoReserva metodoPago) {
        extension.setMetodoPago(metodoPago);
        extension.setEstado(EstadoExtensionReserva.CONFIRMADA);
        extension.setReservaTemporalHasta(OffsetDateTime.now().minusSeconds(1));
        reserva.setFechaFin(extension.getFechaFin());
        reserva.setMontoTotal(reserva.getMontoTotal().add(extension.getMontoTotal()));
        if (reserva.getTokenQr() != null
                && reserva.getTokenQr().equals(habitacion.getTokenQrDinamico())) {
            habitacion.setFechaExpiracionToken(extension.getFechaFin()
                    .atZone(ZoneId.systemDefault()).toOffsetDateTime());
        }
        reservaEstadiaRepository.save(reserva);
    }

    @Scheduled(fixedDelay = 10_000)
    @Transactional
    public void expirarHoldsVencidos() {
        OffsetDateTime ahora = OffsetDateTime.now();
        reservaEstadiaRepository.expirarReservasPendientes(
                EstadoReserva.PENDIENTE_PAGO, EstadoReserva.EXPIRADA, ahora);
        extensionEstadiaRepository.buscarExtensionesVencidas(
                        EstadoExtensionReserva.PENDIENTE_VALIDACION, ahora)
                .forEach(this::cerrarAvisoPagoExtension);
        extensionEstadiaRepository.expirarExtensionesPendientes(
                ESTADOS_EXTENSION_PENDIENTES, EstadoExtensionReserva.EXPIRADA, ahora);
    }

    /**
     * Check-out automático: cada 30 segundos cierra las estadías cuya fecha
     * fin ya pasó y deja sus suites en limpieza, igual que el manual.
     */
    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void checkOutAutomaticosVencidos() {
        procesarCheckOutsAutomaticos();
    }

    private ReservaEstadia confirmarPago(ReservaEstadia reserva, MetodoPagoReserva metodoPago) {
        if (reserva.getHabitacion() == null) {
            throw new IllegalStateException("La reserva no tiene una habitación asignada.");
        }
        reserva.setMetodoPago(metodoPago);
        reserva.setEstadoReserva(EstadoReserva.CONFIRMADA);
        reserva.setFechaPago(LocalDateTime.now());
        reserva.setReservaTemporalHasta(null);
        reserva.setTokenQr(UUID.randomUUID().toString());
        return reservaEstadiaRepository.save(reserva);
    }

    private void registrarPagoSimulado(ReservaEstadia reserva, MetodoPagoReserva metodoPago) {
        String referencia = "SIM-" + UUID.randomUUID();
        LocalDateTime fechaPago = LocalDateTime.now();
        ComprobantePago comprobante = comprobantePagoRepository.save(ComprobantePago.builder()
                .numeroComprobante(referencia)
                .fechaEmision(fechaPago)
                .montoTotal(reserva.getMontoTotal())
                .metodoPago(metodoPago.name())
                .estado("APROBADO_SIMULADO")
                .idReserva(reserva.getId())
                .build());
        transaccionPagoRepository.save(TransaccionPago.builder()
                .comprobantePago(comprobante)
                .tipoTransaccion("PAGO_SIMULADO")
                .monto(reserva.getMontoTotal())
                .referencia(referencia)
                .fechaTransaccion(fechaPago)
                .estado("APROBADO_SIMULADO")
                .build());
    }

    /**
     * El check-in deja la suite {@code OCUPADA} en el rack y liga el QR
     * de la reserva a la habitación: así la carta de room service sabe a
     * qué suite entregar y el selector deja de mostrar suites libres.
     */
    private void marcarSuiteOcupada(ReservaEstadia reserva) {
        Habitacion habitacion = reserva.getHabitacion();
        if (habitacion == null) {
            return;
        }
        habitacion.setEstadoRack("OCUPADA");
        habitacion.setTokenQrDinamico(reserva.getTokenQr());
        habitacion.setFechaExpiracionToken(reserva.getFechaFin() == null ? null
                : reserva.getFechaFin().atZone(ZoneId.systemDefault()).toOffsetDateTime());
    }

    /**
     * Devuelve la suite al rack al cancelar la reserva, siempre que el
     * QR que tiene la habitación siga siendo el de esta reserva.
     */
    private void liberarSuite(ReservaEstadia reserva) {
        Habitacion habitacion = reserva.getHabitacion();
        if (habitacion == null) {
            return;
        }
        if (esEstadoRackOcupado(habitacion.getEstadoRack())) {
            habitacion.setEstadoRack("LIBRE");
        }
        if (habitacion.getTokenQrDinamico() != null
                && habitacion.getTokenQrDinamico().equals(reserva.getTokenQr())) {
            habitacion.setFechaExpiracionToken(OffsetDateTime.now().minusSeconds(1));
        }
    }

    private ReservaEstadia buscarReservaPropia(Long reservaId, String correoCliente) {
        return reservaEstadiaRepository
                .findByIdAndClienteCorreoElectronicoIgnoreCase(reservaId, correoCliente)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró esa reserva."));
    }

    private void validarReservaPendienteDePago(ReservaEstadia reserva) {
        if (reserva.getEstadoReserva() != EstadoReserva.PENDIENTE_PAGO) {
            throw new IllegalStateException("La reserva ya no está pendiente de pago.");
        }
        if (reserva.getReservaTemporalHasta() != null
                && !reserva.getReservaTemporalHasta().isAfter(OffsetDateTime.now())) {
            throw new IllegalStateException("El tiempo para pagar venció; la habitación quedó disponible.");
        }
    }

    private void validarExtensionPendienteDePago(ExtensionEstadia extension) {
        if (extension.getEstado() != EstadoExtensionReserva.PENDIENTE_PAGO) {
            throw new IllegalStateException("La ampliación ya no está pendiente de pago.");
        }
        validarVigenciaExtension(extension);
    }

    private void validarExtensionPendienteDeValidacion(ExtensionEstadia extension) {
        if (extension.getEstado() != EstadoExtensionReserva.PENDIENTE_VALIDACION) {
            throw new IllegalStateException("La ampliación ya no está pendiente de validación.");
        }
        validarVigenciaExtension(extension);
    }

    private void validarVigenciaExtension(ExtensionEstadia extension) {
        if (!extension.getReservaTemporalHasta().isAfter(OffsetDateTime.now())) {
            throw new IllegalStateException("El tiempo para pagar la ampliación venció.");
        }
    }

    private boolean estaDisponible(Habitacion habitacion, LocalDateTime inicio, LocalDateTime fin) {
        if (!estadoRackPermiteReserva(habitacion) || tieneAveriaAbierta(habitacion.getId())) {
            return false;
        }
        return !tieneCruceActivo(habitacion.getId(), inicio, fin);
    }

    private boolean estadoRackPermiteReserva(Habitacion habitacion) {
        String estadoRack = habitacion.getEstadoRack();
        return estadoRack != null && (estadoRack.equalsIgnoreCase("LIBRE")
                || estadoRack.equalsIgnoreCase("DISPONIBLE")
                || esEstadoRackOcupado(estadoRack));
    }

    private boolean esEstadoRackOcupado(String estadoRack) {
        return estadoRack != null && (estadoRack.equalsIgnoreCase("OCUPADA")
                || estadoRack.equalsIgnoreCase("OCUPADO"));
    }

    private boolean estadoEnMantenimiento(String estadoRack) {
        return "LIMPIEZA".equalsIgnoreCase(estadoRack)
                || "AVERIA".equalsIgnoreCase(estadoRack);
    }

    private boolean tieneAveriaAbierta(Integer habitacionId) {
        return reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(
                habitacionId, ESTADOS_AVERIA_ABIERTOS).isPresent();
    }

    private boolean habitacionDisponibleParaExtension(Habitacion habitacion, ReservaEstadia reserva,
                                                       LocalDateTime inicio, LocalDateTime fin) {
        return habitacionDisponibleParaExtension(habitacion, reserva, inicio, fin, null);
    }

    private boolean habitacionDisponibleParaExtension(Habitacion habitacion, ReservaEstadia reserva,
                                                       LocalDateTime inicio, LocalDateTime fin,
                                                       Long extensionExcluir) {
        String estadoRack = habitacion.getEstadoRack();
        boolean suiteOcupadaPorEstaReserva = esEstadoRackOcupado(estadoRack)
                && reserva.getHabitacion() != null
                && Objects.equals(reserva.getHabitacion().getId(), habitacion.getId());
        if (estadoRack == null || !(estadoRack.equalsIgnoreCase("LIBRE")
                || estadoRack.equalsIgnoreCase("DISPONIBLE") || suiteOcupadaPorEstaReserva)
                || tieneAveriaAbierta(habitacion.getId())) {
            return false;
        }
        if (reservaEstadiaRepository.existeCruceActivo(habitacion.getId(), inicio, fin,
                ESTADOS_QUE_OCUPAN_HABITACION, EstadoReserva.PENDIENTE_PAGO,
                OffsetDateTime.now())) {
            return false;
        }
        if (extensionExcluir == null) {
            return !extensionEstadiaRepository.existeCrucePendiente(
                    habitacion.getId(), inicio, fin, ESTADOS_EXTENSION_PENDIENTES,
                    OffsetDateTime.now());
        }
        return !extensionEstadiaRepository.existeOtroCrucePendiente(
                extensionExcluir, habitacion.getId(), inicio, fin,
                ESTADOS_EXTENSION_PENDIENTES, OffsetDateTime.now());
    }

    private boolean tieneCruceActivo(Integer habitacionId, LocalDateTime inicio, LocalDateTime fin) {
        return reservaEstadiaRepository.existeCruceActivo(habitacionId, inicio, fin,
                ESTADOS_QUE_OCUPAN_HABITACION, EstadoReserva.PENDIENTE_PAGO,
                OffsetDateTime.now())
                || extensionEstadiaRepository.existeCrucePendiente(
                habitacionId, inicio, fin, ESTADOS_EXTENSION_PENDIENTES,
                OffsetDateTime.now());
    }

    private void validarDisponibilidad(Habitacion habitacion, LocalDateTime inicio,
                                       LocalDateTime fin) {
        if (!estaDisponible(habitacion, inicio, fin)) {
            throw new IllegalStateException("La habitación ya está ocupada en ese horario.");
        }
    }

    private void validarCapacidad(TipoHabitacion tipo, Integer cantidadPersonas) {
        if (cantidadPersonas == null || cantidadPersonas < 1
                || cantidadPersonas > tipo.getCapacidadMaxima()) {
            throw new IllegalArgumentException("La cantidad de personas supera la capacidad de la suite.");
        }
    }

    private LocalDateTime calcularInicio(LocalDate fechaReserva, java.time.LocalTime horaInicio) {
        if (fechaReserva == null || horaInicio == null) {
            throw new IllegalArgumentException("Selecciona la fecha y hora de ingreso.");
        }
        return fechaReserva.atTime(horaInicio);
    }

    private LocalDateTime calcularFin(LocalDateTime inicio, ModalidadTurno modalidad) {
        if (modalidad.getDuracionHoras() == null || modalidad.getDuracionHoras().signum() <= 0) {
            throw new IllegalStateException("La duración seleccionada no es válida.");
        }
        int minutos = modalidad.getDuracionHoras().multiply(BigDecimal.valueOf(60)).intValueExact();
        return inicio.plusMinutes(minutos);
    }

    private void validarFechaFutura(LocalDateTime inicio) {
        if (!inicio.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Selecciona una hora de ingreso futura.");
        }
    }

    private TarifaHabitacion buscarTarifa(Integer tipoId, Integer modalidadId, LocalDate fecha) {
        return tarifaHabitacionRepository.findByIdIdTipoHabitacion(tipoId).stream()
                .filter(tarifa -> tarifa.getId().getIdModalidad().equals(modalidadId))
                .filter(tarifa -> !fecha.isBefore(tarifa.getVigenciaDesde())
                        && !fecha.isAfter(tarifa.getVigenciaHasta()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No hay una tarifa vigente para esa suite y duración en la fecha elegida."));
    }
}
