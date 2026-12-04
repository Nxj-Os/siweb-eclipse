package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dao.ReservaEstadiaRepository;
import pe.com.eclipsesuites.dao.AgendaNotificacionRepository;
import pe.com.eclipsesuites.dto.response.PedidoItemResponseDTO;
import pe.com.eclipsesuites.dto.response.PedidoResponseDTO;
import pe.com.eclipsesuites.entity.Cliente;
import pe.com.eclipsesuites.entity.AgendaNotificacion;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TipoAveria;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.IRoomServiceService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmpleadoNotificacionesApiController.class)
@Import(SecurityConfig.class)
class EmpleadoNotificacionesApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservaEstadiaRepository reservaEstadiaRepository;

    @MockitoBean
    private AgendaNotificacionRepository agendaNotificacionRepository;

    @MockitoBean
    private OrdenLimpiezaRepository ordenLimpiezaRepository;

    @MockitoBean
    private ReporteAveriaRepository reporteAveriaRepository;

    @MockitoBean
    private IRoomServiceService roomServiceService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    private ReservaEstadia reservaCheckIn() {
        return ReservaEstadia.builder()
                .id(12L)
                .cliente(Cliente.builder().nombre("Ana").apellido("Torres").build())
                .tipoHabitacion(TipoHabitacion.builder().id(3).nombreTematico("Suite Panorámica").build())
                .habitacion(Habitacion.builder().id(9).numHabitacion("101").build())
                .cantidadPersonas(2)
                .montoTotal(new BigDecimal("170.00"))
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .fechaCheckIn(LocalDateTime.now().minusMinutes(4))
                .fechaCreacion(LocalDateTime.now().minusMinutes(10))
                .build();
    }

    private PedidoResponseDTO comanda() {
        return PedidoResponseDTO.builder()
                .codigo("A1488")
                .estado("RECIBIDO")
                .estadoEtiqueta("Recibido")
                .montoTotal(new BigDecimal("30.00"))
                .numHabitacion("101")
                .fHPedido(OffsetDateTime.now().minusMinutes(1))
                .items(List.of(PedidoItemResponseDTO.builder()
                        .nombre("Hamburguesa clásica")
                        .cantidad(2)
                        .subtotal(new BigDecimal("30.00"))
                        .build()))
                .build();
    }

    private OrdenLimpieza ordenLimpieza() {
        return OrdenLimpieza.builder()
                .id(5L)
                .habitacion(Habitacion.builder().id(9).numHabitacion("101").build())
                .estado(EstadoOrdenLimpieza.PENDIENTE)
                .fechaCreacion(LocalDateTime.now().minusMinutes(3))
                .creadoPor("recepcion1")
                .build();
    }

    private ReporteAveria averia() {
        return ReporteAveria.builder()
                .id(7L)
                .habitacion(Habitacion.builder().id(9).numHabitacion("101").build())
                .tipo(TipoAveria.AGUA)
                .descripcion("Fuga en el baño")
                .estado(EstadoAveria.PENDIENTE)
                .reportadoPor("recepcion1")
                .fechaCreacion(LocalDateTime.now().minusMinutes(2))
                .build();
    }

    private void stubsBase() {
        when(reservaEstadiaRepository.buscarRecientesConCliente(any(Pageable.class)))
                .thenReturn(List.of(reservaCheckIn()));
        when(reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.PENDIENTE_PAGO))
                .thenReturn(1L);
        when(reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.CONFIRMADA))
                .thenReturn(2L);
        when(reservaEstadiaRepository.countByEstadoReserva(EstadoReserva.CHECKED_IN))
                .thenReturn(3L);
        when(roomServiceService.listarPedidos()).thenReturn(List.of(comanda()));
        when(ordenLimpiezaRepository.buscarPorEstadosConHabitacion(any()))
                .thenReturn(List.of(ordenLimpieza()));
        when(ordenLimpiezaRepository.countByEstadoIn(any())).thenReturn(2L);
        when(reporteAveriaRepository.buscarRecientes(any(Pageable.class)))
                .thenReturn(List.of(averia()));
        when(reporteAveriaRepository.countByEstadoIn(any())).thenReturn(1L);
    }

    @Test
    void notificaciones_sinSesionRetorna401() throws Exception {
        mockMvc.perform(get("/api/empleado/novedades"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(reservaEstadiaRepository, agendaNotificacionRepository, roomServiceService);
    }

    @Test
    void notificaciones_clienteNoTienePermiso() throws Exception {
        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("ana@example.com").roles("CLIENTE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reservaEstadiaRepository, agendaNotificacionRepository, roomServiceService);
    }

    @Test
    void notificaciones_recepcionVeReservasYComandas() throws Exception {
        stubsBase();

        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.reservasNuevas").value(1))
                .andExpect(jsonPath("$.resumen.pendientesCheckIn").value(2))
                .andExpect(jsonPath("$.resumen.reservasEnCurso").value(3))
                .andExpect(jsonPath("$.resumen.comandasActivas").value(1))
                .andExpect(jsonPath("$.resumen.limpiezasActivas").value(2))
                .andExpect(jsonPath("$.resumen.averiasAbiertas").value(1))
                .andExpect(jsonPath("$.notificaciones.length()").value(4))
                .andExpect(jsonPath("$.notificaciones[0].tipo").value("COMANDA"))
                .andExpect(jsonPath("$.notificaciones[0].titulo").value("Comanda A1488 · suite 101"))
                .andExpect(jsonPath("$.notificaciones[0].enlace")
                        .value("/empleado/roomservice?comanda=A1488"))
                .andExpect(jsonPath("$.notificaciones[1].tipo").value("AVERIA"))
                .andExpect(jsonPath("$.notificaciones[1].titulo")
                        .value("Avería de agua en suite 101"))
                .andExpect(jsonPath("$.notificaciones[1].enlace")
                        .value("/empleado/averias?inc=7"))
                .andExpect(jsonPath("$.notificaciones[2].tipo").value("LIMPIEZA"))
                .andExpect(jsonPath("$.notificaciones[2].enlace")
                        .value("/empleado/limpieza?orden=5"))
                .andExpect(jsonPath("$.notificaciones[3].tipo").value("CHECK_IN"))
                .andExpect(jsonPath("$.notificaciones[3].estado").value("CHECKED_IN"))
                .andExpect(jsonPath("$.notificaciones[3].enlace")
                        .value("/empleado/recepcion?reserva=12&suite=101"))
                .andExpect(jsonPath("$.notificaciones[3].detalle")
                        .value("Suite Panorámica · suite 101 · 2 personas · S/ 170.00"));
    }

    @Test
    void notificaciones_checkOutDirigeALaVistaRapida() throws Exception {
        stubsBase();
        ReservaEstadia salida = reservaCheckIn();
        salida.setEstadoReserva(EstadoReserva.CHECKED_OUT);
        salida.setFechaCheckIn(LocalDateTime.now());
        when(reservaEstadiaRepository.buscarRecientesConCliente(any(Pageable.class)))
                .thenReturn(List.of(salida));

        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificaciones[0].tipo").value("CHECKOUT"))
                .andExpect(jsonPath("$.notificaciones[0].enlace")
                        .value("/empleado/checkout?reserva=12"));
    }

    @Test
    void notificaciones_roomserviceTambienTieneAcceso() throws Exception {
        stubsBase();

        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("miguel").roles("ROOMSERVICE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificaciones.length()").value(1))
                .andExpect(jsonPath("$.notificaciones[0].tipo").value("COMANDA"))
                .andExpect(jsonPath("$.resumen.comandasActivas").value(1))
                .andExpect(jsonPath("$.resumen.reservasNuevas").value(0));
    }

    @Test
    void notificaciones_limpiezaSoloVeSalidasYLimpiezas() throws Exception {
        stubsBase();
        ReservaEstadia salida = reservaCheckIn();
        salida.setEstadoReserva(EstadoReserva.CHECKED_OUT);
        salida.setFechaCheckOut(LocalDateTime.now().minusMinutes(1));
        when(reservaEstadiaRepository.buscarRecientesConClientePorEstado(
                eq(EstadoReserva.CHECKED_OUT), any(Pageable.class)))
                .thenReturn(List.of(salida));

        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("elena").roles("LIMPIEZA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificaciones.length()").value(2))
                .andExpect(jsonPath("$.notificaciones[0].tipo").value("CHECKOUT"))
                .andExpect(jsonPath("$.notificaciones[0].enlace")
                        .value("/empleado/limpieza"))
                .andExpect(jsonPath("$.notificaciones[1].tipo").value("LIMPIEZA"))
                .andExpect(jsonPath("$.resumen.limpiezasActivas").value(2))
                .andExpect(jsonPath("$.resumen.comandasActivas").value(0));
    }

    @Test
    void notificacionesIncluyenPagoReportadoYEnlazanLaReservaDeRecepcion() throws Exception {
        stubsBase();
        AgendaNotificacion pago = new AgendaNotificacion();
        pago.id = 31L;
        pago.titulo = "Pago por validar · Reserva #12";
        pago.detalle = "Ana Torres · reporta un pago por Yape · habitación 101 · S/ 80.00";
        pago.eventoId = 12L;
        pago.destinatario = "RECEPCION";
        pago.fecha = LocalDateTime.now();
        when(agendaNotificacionRepository.findTop20ByDestinatarioOrderByFechaDesc("RECEPCION"))
                .thenReturn(List.of(pago));

        mockMvc.perform(get("/api/empleado/novedades")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificaciones[0].tipo").value("PAGO"))
                .andExpect(jsonPath("$.notificaciones[0].titulo")
                        .value("Pago por validar · Reserva #12"))
                .andExpect(jsonPath("$.notificaciones[0].estado").value("PENDIENTE_VALIDACION"))
                .andExpect(jsonPath("$.notificaciones[0].enlace")
                        .value("/recepcion/reservas#reserva-12"));
    }
}
