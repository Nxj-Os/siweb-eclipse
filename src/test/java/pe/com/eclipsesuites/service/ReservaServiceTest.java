package pe.com.eclipsesuites.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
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
import pe.com.eclipsesuites.dto.response.CheckoutDetalleResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.dto.response.HorarioHabitacionResponseDTO;
import pe.com.eclipsesuites.entity.Cliente;
import pe.com.eclipsesuites.entity.AgendaNotificacion;
import pe.com.eclipsesuites.entity.ComprobantePago;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.EstadoExtensionReserva;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.ExtensionEstadia;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;
import pe.com.eclipsesuites.entity.ModalidadTurno;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TarifaHabitacion;
import pe.com.eclipsesuites.entity.TarifaHabitacionPK;
import pe.com.eclipsesuites.entity.TransaccionPago;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.impl.ReservaServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    private static final LocalDate FECHA_FUTURA = LocalDate.of(2099, 6, 15);

    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private AgendaNotificacionRepository agendaNotificacionRepository;
    @Mock
    private TipoHabitacionRepository tipoHabitacionRepository;
    @Mock
    private ModalidadTurnoRepository modalidadTurnoRepository;
    @Mock
    private HabitacionRepository habitacionRepository;
    @Mock
    private TarifaHabitacionRepository tarifaHabitacionRepository;
    @Mock
    private ReservaEstadiaRepository reservaEstadiaRepository;
    @Mock
    private ComprobantePagoRepository comprobantePagoRepository;
    @Mock
    private TransaccionPagoRepository transaccionPagoRepository;
    @Mock
    private ExtensionEstadiaRepository extensionEstadiaRepository;

    @Mock
    private OrdenLimpiezaRepository ordenLimpiezaRepository;

    @Mock
    private ReporteAveriaRepository reporteAveriaRepository;

    @InjectMocks
    private ReservaServiceImpl reservaService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reservaService, "demoMode", true);
    }

    @Test
    void crearReservaRetieneHabitacionFisicaCincoMinutosConTarifaVigente() {
        Cliente cliente = Cliente.builder().correoElectronico("ana@example.com").build();
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).capacidadMaxima((short) 2).build();
        ModalidadTurno modalidad = modalidad();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("125.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(cliente));
        when(tipoHabitacionRepository.findById(3)).thenReturn(Optional.of(tipo));
        when(modalidadTurnoRepository.findById(5)).thenReturn(Optional.of(modalidad));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(reservaEstadiaRepository.save(any(ReservaEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservaEstadia reserva = reservaService.crearReserva("ana@example.com",
                request(3, 27, 5, FECHA_FUTURA, 2));

        assertEquals(EstadoReserva.PENDIENTE_PAGO, reserva.getEstadoReserva());
        assertEquals(MetodoPagoReserva.EFECTIVO, reserva.getMetodoPago());
        assertEquals(new BigDecimal("125.00"), reserva.getMontoTotal());
        assertSame(tipo, reserva.getTipoHabitacion());
        assertSame(habitacion, reserva.getHabitacion());
        assertNotNull(reserva.getReservaTemporalHasta());
        assertEquals(true, reserva.getReservaTemporalHasta().isAfter(OffsetDateTime.now()));
        verify(reservaEstadiaRepository).save(reserva);
    }

    @Test
    void crearReservaPersonalizadaCalculaPrecioYSalidaDesdeLasCuatroHoras() {
        Cliente cliente = Cliente.builder().correoElectronico("ana@example.com").build();
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).capacidadMaxima((short) 2).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        ReservaRequestDTO solicitud = request(3, 27, null, FECHA_FUTURA, 2);
        solicitud.setDuracionPersonalizada(true);
        solicitud.setHorasPersonalizadas(5);
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(cliente));
        when(tipoHabitacionRepository.findById(3)).thenReturn(Optional.of(tipo));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(reservaEstadiaRepository.save(any(ReservaEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservaEstadia reserva = reservaService.crearReserva("ana@example.com", solicitud);

        assertEquals(new BigDecimal("5"), reserva.getDuracionHoras());
        assertEquals(FECHA_FUTURA.atTime(23, 0), reserva.getFechaFin());
        assertEquals(new BigDecimal("100.00"), reserva.getMontoTotal());
    }

    @Test
    void crearReservaPersonalizadaDeDosHorasConservaDuracionPrecioYSalida() {
        Cliente cliente = Cliente.builder().correoElectronico("ana@example.com").build();
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).capacidadMaxima((short) 2).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        ReservaRequestDTO solicitud = request(3, 27, null, FECHA_FUTURA, 2);
        solicitud.setDuracionPersonalizada(true);
        solicitud.setHorasPersonalizadas(2);
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(cliente));
        when(tipoHabitacionRepository.findById(3)).thenReturn(Optional.of(tipo));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(reservaEstadiaRepository.save(any(ReservaEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservaEstadia reserva = reservaService.crearReserva("ana@example.com", solicitud);

        assertEquals(new BigDecimal("2"), reserva.getDuracionHoras());
        assertEquals(FECHA_FUTURA.atTime(20, 0), reserva.getFechaFin());
        assertEquals(new BigDecimal("40.00"), reserva.getMontoTotal());
    }

    @Test
    void calendarioDeHabitacionMuestraLasHorasOcupadasYLibres() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("509")
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .estadoRack("OCUPADO")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .fechaInicio(FECHA_FUTURA.atTime(18, 30))
                .fechaFin(FECHA_FUTURA.atTime(20, 30))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        ExtensionEstadia extension = ExtensionEstadia.builder()
                .fechaInicio(FECHA_FUTURA.atTime(21, 0))
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .estado(EstadoExtensionReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(5))
                .build();
        when(habitacionRepository.findById(27)).thenReturn(Optional.of(habitacion));
        when(reservaEstadiaRepository.buscarOcupacionClientePorHabitacion(
                eq(27), any(), eq(EstadoReserva.PENDIENTE_PAGO),
                eq(FECHA_FUTURA.atStartOfDay()), eq(FECHA_FUTURA.plusDays(1).atStartOfDay()),
                any(OffsetDateTime.class))).thenReturn(List.of(reserva));
        when(extensionEstadiaRepository.buscarExtensionesPendientesDeHabitacion(
                eq(27), eq(FECHA_FUTURA.atStartOfDay()),
                eq(FECHA_FUTURA.plusDays(1).atStartOfDay()),
                eq(EstadoExtensionReserva.PENDIENTE_PAGO), any(OffsetDateTime.class)))
                .thenReturn(List.of(extension));

        HorarioHabitacionResponseDTO calendario = reservaService.consultarHorarioHabitacion(
                3, 27, FECHA_FUTURA);

        assertEquals(24, calendario.horas().size());
        assertEquals("DISPONIBLE", calendario.horas().get(0).estado());
        assertEquals("DISPONIBLE", calendario.horas().get(17).estado());
        assertEquals("OCUPADA", calendario.horas().get(18).estado());
        assertEquals("OCUPADA", calendario.horas().get(19).estado());
        assertEquals("OCUPADA", calendario.horas().get(20).estado());
        assertEquals("OCUPADA", calendario.horas().get(21).estado());
        assertEquals("DISPONIBLE", calendario.horas().get(22).estado());
    }

    @Test
    void estadoOcupadoLegadoNoBloqueaDisponibilidadFueraDeLaReserva() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .estadoRack("OCUPADO")
                .build();
        when(tipoHabitacionRepository.existsById(3)).thenReturn(true);
        when(habitacionRepository.findByTipoHabitacionId(3)).thenReturn(List.of(habitacion));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);

        Set<Integer> disponibles = reservaService.listarHabitacionesDisponibles(
                3, FECHA_FUTURA.atTime(22, 0), FECHA_FUTURA.atTime(23, 0));

        assertTrue(disponibles.contains(27));
    }

    @Test
    void limpiezaPendienteBloqueaElCalendarioHastaQueLaHabitacionEsteLista() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("509")
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .estadoRack("LIMPIEZA")
                .build();
        when(habitacionRepository.findById(27)).thenReturn(Optional.of(habitacion));
        when(reservaEstadiaRepository.buscarOcupacionClientePorHabitacion(
                eq(27), any(), eq(EstadoReserva.PENDIENTE_PAGO),
                eq(FECHA_FUTURA.atStartOfDay()), eq(FECHA_FUTURA.plusDays(1).atStartOfDay()),
                any(OffsetDateTime.class))).thenReturn(List.of());
        when(extensionEstadiaRepository.buscarExtensionesPendientesDeHabitacion(
                eq(27), eq(FECHA_FUTURA.atStartOfDay()),
                eq(FECHA_FUTURA.plusDays(1).atStartOfDay()),
                eq(EstadoExtensionReserva.PENDIENTE_PAGO), any(OffsetDateTime.class)))
                .thenReturn(List.of());

        HorarioHabitacionResponseDTO calendario = reservaService.consultarHorarioHabitacion(
                3, 27, FECHA_FUTURA);

        assertEquals("LIMPIEZA", calendario.horas().get(22).estado());
    }

    @Test
    void disponibilidadExcluyeHabitacionOcupadaConAveriaAbierta() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .estadoRack("OCUPADA")
                .build();
        when(tipoHabitacionRepository.existsById(3)).thenReturn(true);
        when(habitacionRepository.findByTipoHabitacionId(3)).thenReturn(List.of(habitacion));
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(eq(27), any()))
                .thenReturn(Optional.of(ReporteAveria.builder()
                        .estado(EstadoAveria.PENDIENTE).build()));

        Set<Integer> disponibles = reservaService.listarHabitacionesDisponibles(
                3, FECHA_FUTURA.atTime(18, 0), FECHA_FUTURA.atTime(22, 0));

        assertTrue(disponibles.isEmpty());
    }

    @Test
    void crearReservaRechazaCantidadMayorALaCapacidad() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).capacidadMaxima((short) 2).build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("125.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(Cliente.builder().correoElectronico("ana@example.com").build()));
        when(tipoHabitacionRepository.findById(3)).thenReturn(Optional.of(tipo));
        when(modalidadTurnoRepository.findById(5)).thenReturn(Optional.of(modalidad()));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(
                Habitacion.builder().id(27).tipoHabitacion(tipo).estadoRack("LIBRE").build()));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> reservaService.crearReserva(
                        "ana@example.com", request(3, 27, 5, FECHA_FUTURA, 3)));
        assertEquals("La cantidad de personas supera la capacidad de la suite.", error.getMessage());
    }

    @Test
    void pagoDeDemoConfirmaReservaYLimpiaRetencion() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .habitacion(Habitacion.builder().id(27).build())
                .montoTotal(new BigDecimal("80.00"))
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(4))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(comprobantePagoRepository.save(any(ComprobantePago.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservaEstadia pagada = reservaService.simularPagoReserva(
                "ana@example.com", 11L, MetodoPagoReserva.YAPE);

        assertEquals(EstadoReserva.CONFIRMADA, pagada.getEstadoReserva());
        assertEquals(MetodoPagoReserva.YAPE, pagada.getMetodoPago());
        assertNotNull(pagada.getFechaPago());
        assertNotNull(pagada.getTokenQr());
        org.junit.jupiter.api.Assertions.assertNull(pagada.getReservaTemporalHasta());

        ArgumentCaptor<ComprobantePago> comprobanteCaptor =
                ArgumentCaptor.forClass(ComprobantePago.class);
        verify(comprobantePagoRepository).save(comprobanteCaptor.capture());
        ComprobantePago comprobante = comprobanteCaptor.getValue();
        assertEquals(11L, comprobante.getIdReserva());
        assertEquals(new BigDecimal("80.00"), comprobante.getMontoTotal());
        assertEquals("YAPE", comprobante.getMetodoPago());
        assertEquals("APROBADO_SIMULADO", comprobante.getEstado());
        assertTrue(comprobante.getNumeroComprobante().startsWith("SIM-"));

        ArgumentCaptor<TransaccionPago> transaccionCaptor =
                ArgumentCaptor.forClass(TransaccionPago.class);
        verify(transaccionPagoRepository).save(transaccionCaptor.capture());
        TransaccionPago transaccion = transaccionCaptor.getValue();
        assertSame(comprobante, transaccion.getComprobantePago());
        assertEquals("PAGO_SIMULADO", transaccion.getTipoTransaccion());
        assertEquals(new BigDecimal("80.00"), transaccion.getMonto());
        assertEquals(comprobante.getNumeroComprobante(), transaccion.getReferencia());
        assertEquals("APROBADO_SIMULADO", transaccion.getEstado());
    }

    @Test
    void pagoSimuladoEnPerfilNormalSoloSePermiteConLaBanderaActiva() {
        ReflectionTestUtils.setField(reservaService, "demoMode", false);
        ReflectionTestUtils.setField(reservaService, "pagosSimulacion", true);
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(Habitacion.builder().id(27).build())
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(4))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);

        ReservaEstadia pagada = reservaService.simularPagoReserva(
                "ana@example.com", 11L, MetodoPagoReserva.TARJETA);

        assertEquals(EstadoReserva.CONFIRMADA, pagada.getEstadoReserva());
        assertEquals(MetodoPagoReserva.TARJETA, pagada.getMetodoPago());
        assertNotNull(pagada.getFechaPago());
        assertNotNull(pagada.getTokenQr());
        assertNull(pagada.getReservaTemporalHasta());
    }

    @Test
    void pagoSimuladoRechazaReservaConRetencionVencida() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().minusSeconds(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));

        assertThrows(IllegalStateException.class, () -> reservaService.simularPagoReserva(
                "ana@example.com", 11L, MetodoPagoReserva.YAPE));
        verify(reservaEstadiaRepository, never()).save(any(ReservaEstadia.class));
        verify(comprobantePagoRepository, never()).save(any(ComprobantePago.class));
        verify(transaccionPagoRepository, never()).save(any(TransaccionPago.class));
    }

    @Test
    void solicitudDePagoNotificaARecepcionSinConfirmarLaReserva() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().nombre("Ana").apellido("Torres").build())
                .tipoHabitacion(TipoHabitacion.builder().nombreTematico("Suite Panorámica").build())
                .habitacion(Habitacion.builder().id(27).numHabitacion("316").build())
                .montoTotal(new BigDecimal("80.00"))
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(agendaNotificacionRepository.findFirstByEventoIdAndDestinatarioAndTitulo(
                11L, "RECEPCION", "Pago por validar · Reserva #11"))
                .thenReturn(Optional.empty());

        ReservaEstadia pendiente = reservaService.registrarMetodoPagoReserva(
                "ana@example.com", 11L, MetodoPagoReserva.YAPE, "123456");

        assertSame(reserva, pendiente);
        assertEquals(EstadoReserva.PENDIENTE_PAGO, pendiente.getEstadoReserva());
        assertEquals(MetodoPagoReserva.YAPE, pendiente.getMetodoPago());
        assertTrue(pendiente.getReservaTemporalHasta().isAfter(OffsetDateTime.now()));

        ArgumentCaptor<AgendaNotificacion> avisoCaptor =
                ArgumentCaptor.forClass(AgendaNotificacion.class);
        verify(agendaNotificacionRepository).save(avisoCaptor.capture());
        AgendaNotificacion aviso = avisoCaptor.getValue();
        assertEquals("Pago por validar · Reserva #11", aviso.titulo);
        assertEquals("RECEPCION", aviso.destinatario);
        assertEquals(11L, aviso.eventoId);
        assertTrue(aviso.detalle.contains("Ana Torres"));
        assertTrue(aviso.detalle.contains("reporta un pago por Yape"));
        assertTrue(aviso.detalle.contains("S/ 80.00"));
        assertTrue(aviso.detalle.contains("Código de aprobación reportado: 123456"));
    }

    @Test
    void recepcionConfirmaPagoYGeneraCodigoQr() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .habitacion(Habitacion.builder().id(27).build())
                .fechaInicio(FECHA_FUTURA.atTime(18, 0))
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .metodoPago(MetodoPagoReserva.EFECTIVO)
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(4))
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);

        ReservaEstadia actualizada = reservaService.actualizarEstadoPendiente(
                11L, EstadoReserva.CONFIRMADA);

        assertEquals(EstadoReserva.CONFIRMADA, actualizada.getEstadoReserva());
        assertNotNull(actualizada.getTokenQr());
        verify(reservaEstadiaRepository).save(reserva);
    }

    @Test
    void ampliacionRetieneLaMismaHabitacionDesdeLaHoraDeSalida() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .fechaInicio(FECHA_FUTURA.atTime(18, 0))
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .montoTotal(new BigDecimal("125.00"))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(modalidadTurnoRepository.findById(5)).thenReturn(Optional.of(modalidad()));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.save(any(ExtensionEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExtensionEstadia extension = reservaService.crearExtension(
                "ana@example.com", 11L, 5);

        assertEquals(EstadoExtensionReserva.PENDIENTE_PAGO, extension.getEstado());
        assertEquals(FECHA_FUTURA.atTime(22, 0), extension.getFechaInicio());
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(2, 0), extension.getFechaFin());
        assertEquals(new BigDecimal("80.00"), extension.getMontoTotal());
        assertEquals(new BigDecimal("4.00"), extension.getDuracionHoras());
    }

    @Test
    void extensionPersonalizadaCotizaDesdeLaTarifaEstandarDeCuatroHoras() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .fechaInicio(FECHA_FUTURA.atTime(18, 0))
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .montoTotal(new BigDecimal("125.00"))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.save(any(ExtensionEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExtensionEstadia extension = reservaService.crearExtensionPersonalizada(
                "ana@example.com", 11L, 3);

        assertEquals(5, extension.getModalidadTurno().getId());
        assertEquals(new BigDecimal("3"), extension.getDuracionHoras());
        assertEquals(FECHA_FUTURA.atTime(22, 0), extension.getFechaInicio());
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(1, 0), extension.getFechaFin());
        assertEquals(new BigDecimal("60.00"), extension.getMontoTotal());
    }

    @Test
    void disponibilidadDeExtensionPersonalizadaDevuelveHorarioYPrecioEstimado() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);

        var disponibilidad = reservaService.consultarDisponibilidadExtension(
                "ana@example.com", 11L, null, 3);

        assertTrue(disponibilidad.disponible());
        assertEquals(FECHA_FUTURA.atTime(22, 0), disponibilidad.fechaInicio());
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(1, 0), disponibilidad.fechaFin());
        assertEquals(new BigDecimal("60.00"), disponibilidad.precioEstimado());
    }

    @Test
    void disponibilidadDeExtensionSeBloqueaSiHayUnaAveriaAbierta() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .tipoHabitacion(tipo)
                .estadoRack("OCUPADA")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(eq(27), any()))
                .thenReturn(Optional.of(ReporteAveria.builder()
                        .estado(EstadoAveria.PENDIENTE).build()));

        var disponibilidad = reservaService.consultarDisponibilidadExtension(
                "ana@example.com", 11L, null, 3);

        assertFalse(disponibilidad.disponible());
    }

    @Test
    void extensionPersonalizadaNoSuperaElMaximoDeSetentaYDosHoras() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(TipoHabitacion.builder().id(3).build())
                .habitacion(Habitacion.builder().id(27).estadoRack("OCUPADA").build())
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));

        assertThrows(IllegalArgumentException.class,
                () -> reservaService.crearExtensionPersonalizada("ana@example.com", 11L, 73));
    }

    @Test
    void pagarExtensionActualizaSalidaQrYConservaVencimientoNoNulo() {
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .estadoRack("OCUPADA")
                .tokenQrDinamico("qr-11")
                .fechaExpiracionToken(FECHA_FUTURA.atTime(22, 0).atZone(
                        java.time.ZoneId.systemDefault()).toOffsetDateTime())
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .tokenQr("qr-11")
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .montoTotal(new BigDecimal("125.00"))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
        ExtensionEstadia extension = ExtensionEstadia.builder()
                .id(31L)
                .reserva(reserva)
                .modalidadTurno(modalidad())
                .duracionHoras(new BigDecimal("4.00"))
                .fechaInicio(FECHA_FUTURA.atTime(22, 0))
                .fechaFin(FECHA_FUTURA.plusDays(1).atTime(2, 0))
                .montoTotal(new BigDecimal("80.00"))
                .estado(EstadoExtensionReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(5))
                .fechaCreacion(LocalDateTime.now())
                .build();
        when(extensionEstadiaRepository.findByIdAndReservaClienteCorreoElectronicoIgnoreCase(
                31L, "ana@example.com")).thenReturn(Optional.of(extension));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeOtroCrucePendiente(
                eq(31L), eq(27), any(LocalDateTime.class), any(LocalDateTime.class),
                any(), any(OffsetDateTime.class))).thenReturn(false);
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(extensionEstadiaRepository.save(extension)).thenReturn(extension);

        ExtensionEstadia pagada = reservaService.simularPagoExtension(
                "ana@example.com", 31L, MetodoPagoReserva.YAPE);

        assertEquals(EstadoExtensionReserva.CONFIRMADA, pagada.getEstado());
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(2, 0), reserva.getFechaFin());
        assertEquals(new BigDecimal("205.00"), reserva.getMontoTotal());
        assertTrue(pagada.getReservaTemporalHasta().isBefore(OffsetDateTime.now()));
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(2, 0),
                habitacion.getFechaExpiracionToken().toLocalDateTime());
    }

    @Test
    void extensionDirectaConfirmaHorarioYAcumulaMontoSinPasarPorPago() {
        ReflectionTestUtils.setField(reservaService, "demoMode", false);
        ReflectionTestUtils.setField(reservaService, "pagoDirecto", true);
        TipoHabitacion tipo = TipoHabitacion.builder().id(3).build();
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .estadoRack("OCUPADA")
                .tokenQrDinamico("qr-11")
                .fechaExpiracionToken(FECHA_FUTURA.atTime(22, 0).atZone(
                        java.time.ZoneId.systemDefault()).toOffsetDateTime())
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .cliente(Cliente.builder().correoElectronico("ana@example.com").build())
                .tipoHabitacion(tipo)
                .habitacion(habitacion)
                .tokenQr("qr-11")
                .fechaFin(FECHA_FUTURA.atTime(22, 0))
                .montoTotal(new BigDecimal("125.00"))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .metodoPago(MetodoPagoReserva.EFECTIVO)
                .build();
        TarifaHabitacion tarifa = TarifaHabitacion.builder()
                .id(new TarifaHabitacionPK(3, 5))
                .precioEstadiaBase(new BigDecimal("80.00"))
                .vigenciaDesde(FECHA_FUTURA.minusDays(1))
                .vigenciaHasta(FECHA_FUTURA.plusDays(1))
                .build();
        when(reservaEstadiaRepository.findByIdAndClienteCorreoElectronicoIgnoreCase(
                11L, "ana@example.com")).thenReturn(Optional.of(reserva));
        when(modalidadTurnoRepository.findAll()).thenReturn(List.of(modalidad()));
        when(habitacionRepository.findByIdForUpdate(27)).thenReturn(Optional.of(habitacion));
        when(tarifaHabitacionRepository.findByIdIdTipoHabitacion(3)).thenReturn(List.of(tarifa));
        when(reservaEstadiaRepository.existeCruceActivo(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                eq(EstadoReserva.PENDIENTE_PAGO), any(OffsetDateTime.class))).thenReturn(false);
        when(extensionEstadiaRepository.existeCrucePendiente(
                eq(27), any(LocalDateTime.class), any(LocalDateTime.class), any(),
                any(OffsetDateTime.class))).thenReturn(false);
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(extensionEstadiaRepository.save(any(ExtensionEstadia.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExtensionEstadia extension = reservaService.crearExtensionPersonalizada(
                "ana@example.com", 11L, 3);

        assertEquals(EstadoExtensionReserva.CONFIRMADA, extension.getEstado());
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(1, 0), reserva.getFechaFin());
        assertEquals(new BigDecimal("185.00"), reserva.getMontoTotal());
        assertTrue(extension.getReservaTemporalHasta().isBefore(OffsetDateTime.now()));
        assertEquals(FECHA_FUTURA.plusDays(1).atTime(1, 0),
                habitacion.getFechaExpiracionToken().toLocalDateTime());
        verify(reservaEstadiaRepository).save(reserva);
    }

    @Test
    void checkInDejaLaSuiteOcupadaYLigaElQrAlRack() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("LIBRE")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CONFIRMADA)
                .tokenQr("qr-11")
                .fechaInicio(LocalDateTime.now().minusHours(1))
                .fechaFin(LocalDateTime.now().plusHours(3))
                .build();
        when(reservaEstadiaRepository.findByTokenQr("qr-11"))
                .thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);

        ReservaEstadia checkIn = reservaService.registrarCheckIn("qr-11");

        assertEquals(EstadoReserva.CHECKED_IN, checkIn.getEstadoReserva());
        assertEquals("OCUPADA", habitacion.getEstadoRack());
        assertEquals("qr-11", habitacion.getTokenQrDinamico());
        assertNotNull(habitacion.getFechaExpiracionToken());
        verify(reservaEstadiaRepository).save(reserva);
    }

    @Test
    void checkInRechazaHabitacionConAveriaAbierta() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .estadoRack("LIBRE")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CONFIRMADA)
                .tokenQr("qr-11")
                .fechaFin(LocalDateTime.now().plusHours(3))
                .build();
        when(reservaEstadiaRepository.findByTokenQr("qr-11")).thenReturn(Optional.of(reserva));
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(eq(27), any()))
                .thenReturn(Optional.of(ReporteAveria.builder()
                        .estado(EstadoAveria.PENDIENTE).build()));

        assertThrows(IllegalStateException.class, () -> reservaService.registrarCheckIn("qr-11"));
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstadoReserva());
        assertEquals("LIBRE", habitacion.getEstadoRack());
    }

    @Test
    void recepcionSoloPuedeRegistrarCheckInDeLaHabitacionDeLaReserva() {
        Habitacion habitacion = Habitacion.builder().id(27).build();
        ReservaEstadia pendiente = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(pendiente));

        assertThrows(IllegalStateException.class,
                () -> reservaService.registrarCheckInRecepcion(11L, 27));
        assertThrows(IllegalArgumentException.class,
                () -> reservaService.registrarCheckInRecepcion(11L, 28));
    }

    @Test
    void recepcionRegistraCheckInYActivaLaSuiteCorrecta() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("LIBRE")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CONFIRMADA)
                .tokenQr("qr-11")
                .fechaFin(LocalDateTime.now().plusHours(3))
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.findByTokenQr("qr-11")).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);

        ReservaEstadia resultado = reservaService.registrarCheckInRecepcion(11L, 27);

        assertSame(reserva, resultado);
        assertEquals(EstadoReserva.CHECKED_IN, reserva.getEstadoReserva());
        assertEquals("OCUPADA", habitacion.getEstadoRack());
        assertEquals("qr-11", habitacion.getTokenQrDinamico());
    }

    @Test
    void checkOutDejaLaSuiteEnLimpiezaYGeneraLaOrden() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("OCUPADA")
                .tokenQrDinamico("qr-11")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .tokenQr("qr-11")
                .fechaFin(LocalDateTime.now().plusHours(2))
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(ordenLimpiezaRepository.save(any(OrdenLimpieza.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        CheckoutResultadoResponseDTO resultado =
                reservaService.registrarCheckOut(11L, "recepcion1");

        assertEquals(EstadoReserva.CHECKED_OUT, reserva.getEstadoReserva());
        assertNotNull(reserva.getFechaCheckOut());
        assertEquals("LIMPIEZA", habitacion.getEstadoRack());
        assertEquals("qr-11", habitacion.getTokenQrDinamico());
        assertTrue(habitacion.getFechaExpiracionToken().isBefore(OffsetDateTime.now()));
        assertEquals("401", resultado.getSuite());

        ArgumentCaptor<OrdenLimpieza> captor = ArgumentCaptor.forClass(OrdenLimpieza.class);
        verify(ordenLimpiezaRepository).save(captor.capture());
        assertEquals(EstadoOrdenLimpieza.PENDIENTE, captor.getValue().getEstado());
        assertEquals("recepcion1", captor.getValue().getCreadoPor());
        assertSame(reserva, captor.getValue().getReserva());
    }

    @Test
    void checkOutMantieneLaHabitacionBloqueadaSiTieneAveriaAbierta() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("OCUPADA")
                .build();
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .fechaFin(LocalDateTime.now().plusHours(1))
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(reserva));
        when(reservaEstadiaRepository.save(reserva)).thenReturn(reserva);
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(eq(27), any()))
                .thenReturn(Optional.of(ReporteAveria.builder()
                        .estado(EstadoAveria.EN_PROCESO).build()));
        when(ordenLimpiezaRepository.save(any(OrdenLimpieza.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        reservaService.registrarCheckOut(11L, "recepcion1");

        assertEquals("AVERIA", habitacion.getEstadoRack());
    }

    @Test
    void detalleCheckOutMuestraEstadoYFechaDeSalidaProcesada() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(12L)
                .cliente(Cliente.builder().nombre("Ana").apellido("Torres").build())
                .tipoHabitacion(TipoHabitacion.builder().nombreTematico("Suite Básica").build())
                .habitacion(Habitacion.builder().numHabitacion("202").build())
                .fechaInicio(LocalDateTime.now().minusDays(1))
                .fechaFin(LocalDateTime.now().minusHours(2))
                .fechaCheckOut(LocalDateTime.now().minusMinutes(20))
                .estadoReserva(EstadoReserva.CHECKED_OUT)
                .build();
        when(reservaEstadiaRepository.findById(12L)).thenReturn(Optional.of(reserva));

        CheckoutDetalleResponseDTO detalle = reservaService.obtenerDetalleCheckOut(12L);

        assertEquals("202", detalle.getSuite());
        assertEquals("Ana Torres", detalle.getHuesped());
        assertEquals("CHECKED_OUT", detalle.getEstadoReserva());
        assertNotNull(detalle.getFechaCheckOut());
        assertTrue(detalle.isVencida());
        assertFalse(detalle.isPuedeProcesar());
    }

    @Test
    void checkOutRequiereUnaEstadiaEnCurso() {
        ReservaEstadia reserva = ReservaEstadia.builder()
                .id(11L)
                .estadoReserva(EstadoReserva.CONFIRMADA)
                .build();
        when(reservaEstadiaRepository.findById(11L)).thenReturn(Optional.of(reserva));

        assertThrows(IllegalStateException.class,
                () -> reservaService.registrarCheckOut(11L, "recepcion1"));
        verify(ordenLimpiezaRepository, never()).save(any(OrdenLimpieza.class));
    }

    @Test
    void checkOutAutomaticoCierraSoloLasEstadiasVencidas() {
        Habitacion habitacion = Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("OCUPADA")
                .tokenQrDinamico("qr-12")
                .build();
        ReservaEstadia vencida = ReservaEstadia.builder()
                .id(12L)
                .habitacion(habitacion)
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .tokenQr("qr-12")
                .fechaFin(LocalDateTime.now().minusMinutes(5))
                .build();
        when(reservaEstadiaRepository.buscarEnCursoVencidas(
                eq(EstadoReserva.CHECKED_IN), any(LocalDateTime.class)))
                .thenReturn(List.of(vencida));
        when(reservaEstadiaRepository.save(vencida)).thenReturn(vencida);
        when(ordenLimpiezaRepository.save(any(OrdenLimpieza.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        int procesados = reservaService.procesarCheckOutsAutomaticos();

        assertEquals(1, procesados);
        assertEquals(EstadoReserva.CHECKED_OUT, vencida.getEstadoReserva());
        assertEquals("LIMPIEZA", habitacion.getEstadoRack());
        assertEquals("qr-12", habitacion.getTokenQrDinamico());
        assertTrue(habitacion.getFechaExpiracionToken().isBefore(OffsetDateTime.now()));
        verify(ordenLimpiezaRepository).save(any(OrdenLimpieza.class));
    }

    private ReservaRequestDTO request(Integer tipoId, Integer habitacionId, Integer modalidadId,
                                      LocalDate fecha, Integer personas) {
        ReservaRequestDTO request = new ReservaRequestDTO();
        request.setTipoHabitacionId(tipoId);
        request.setHabitacionId(habitacionId);
        request.setModalidadId(modalidadId);
        request.setFechaReserva(fecha);
        request.setHoraInicio(LocalTime.of(18, 0));
        request.setCantidadPersonas(personas);
        return request;
    }

    private ModalidadTurno modalidad() {
        return ModalidadTurno.builder()
                .id(5)
                .nombreTurno("4 horas")
                .duracionHoras(new BigDecimal("4.00"))
                .horaInicioFija(LocalTime.of(18, 0))
                .horaFinFija(LocalTime.of(22, 0))
                .permiteAmanecida(false)
                .build();
    }
}
