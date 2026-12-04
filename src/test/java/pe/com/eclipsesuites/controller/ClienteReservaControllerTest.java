package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.request.ReservaRequestDTO;
import pe.com.eclipsesuites.entity.Cliente;
import pe.com.eclipsesuites.entity.EstadoExtensionReserva;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.ExtensionEstadia;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;
import pe.com.eclipsesuites.entity.ModalidadTurno;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TarifaHabitacion;
import pe.com.eclipsesuites.entity.TarifaHabitacionPK;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.dto.response.ExtensionDisponibilidadResponseDTO;
import pe.com.eclipsesuites.dto.response.HorarioHabitacionResponseDTO;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.IClientePerfilService;
import pe.com.eclipsesuites.service.IReservaService;
import pe.com.eclipsesuites.service.QrCodeService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(value = {ClienteReservaController.class, RecepcionReservaController.class,
        HomeController.class}, properties = "app.demo-mode=true")
@Import(SecurityConfig.class)
class ClienteReservaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IReservaService reservaService;

    @MockitoBean
    private IClientePerfilService clientePerfilService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    @MockitoBean
    private QrCodeService qrCodeService;

    @Test
    void nuevaReservaSinSuiteRedirigeAlCatalogo() throws Exception {
        mockMvc.perform(get("/cliente/reservas/nueva")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().is3xxRedirection())
                .andExpect(view().name("redirect:/inicio"));
    }

    @Test
    void crearReservaConDuracionPersonalizadaEnviaLasHorasElegidas() throws Exception {
        when(reservaService.crearReserva(eq("cliente@example.com"), any(ReservaRequestDTO.class)))
                .thenReturn(reservaPendiente());

        mockMvc.perform(post("/cliente/reservas")
                        .param("tipoHabitacionId", "3")
                        .param("habitacionId", "27")
                        .param("duracionPersonalizada", "true")
                        .param("horasPersonalizadas", "2")
                        .param("fechaReserva", "2099-06-15")
                        .param("horaInicio", "18:00")
                        .param("cantidadPersonas", "2")
                        .with(user("cliente@example.com").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(view().name("redirect:/cliente/reservas/17/pago"));

        ArgumentCaptor<ReservaRequestDTO> solicitudCaptor =
                ArgumentCaptor.forClass(ReservaRequestDTO.class);
        verify(reservaService).crearReserva(eq("cliente@example.com"), solicitudCaptor.capture());
        assertTrue(solicitudCaptor.getValue().isDuracionPersonalizada());
        assertEquals(2, solicitudCaptor.getValue().getHorasPersonalizadas());
    }

    @Test
    void nuevaReservaMuestraSeleccionDeHabitacionDuracionYVistaPrevia() throws Exception {
        TipoHabitacion tipo = tipoHabitacion();
        configurarFormulario(tipo);

        mockMvc.perform(get("/cliente/reservas/nueva").param("tipoId", "3")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(view().name("cliente/reserva-paso1"))
                .andExpect(content().string(containsString("Elige habitación y horario")))
                .andExpect(content().string(containsString("Habitación 509")))
                .andExpect(content().string(containsString("Modo demo")))
                .andExpect(content().string(containsString("Vista previa")))
                .andExpect(content().string(containsString("Personalizar duración")))
                .andExpect(content().string(containsString("Horario de la habitación")))
                .andExpect(content().string(containsString("max=\"72\"")));
    }

    @Test
    void nuevaReservaRenderizaDatosDeSuiteTurnoYTarifa() throws Exception {
        TipoHabitacion tipo = tipoHabitacion();
        configurarFormulario(tipo);
        when(reservaService.listarTarifas()).thenReturn(List.of(
                TarifaHabitacion.builder()
                        .id(new TarifaHabitacionPK(3, 5))
                        .precioEstadiaBase(new BigDecimal("125.00"))
                        .vigenciaDesde(LocalDate.of(2026, 1, 1))
                        .vigenciaHasta(LocalDate.of(2027, 1, 1))
                        .build()));

        mockMvc.perform(get("/cliente/reservas/nueva").param("tipoId", "3")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Suite Galaxia")))
                .andExpect(content().string(containsString("Qué incluye")))
                .andExpect(content().string(containsString("data-precio=\"125.00\"")))
                .andExpect(content().string(containsString("4 horas")));
    }

    @Test
    void detalleMuestraEstadoYResumenDeLaReserva() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setDuracionHoras(new BigDecimal("2.00"));
        reserva.setMontoTotal(new BigDecimal("62.50"));
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));

        mockMvc.perform(get("/cliente/reservas/17")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(view().name("cliente/confirmacion-reserva"))
                .andExpect(content().string(containsString("Suite Galaxia")))
                .andExpect(content().string(containsString("<dt>Duración inicial</dt><dd>2 horas</dd>")))
                .andExpect(content().string(containsString("S/ 62.50")));
    }

    @Test
    void detalleDePagoReportadoInformaRevisionYEsperaLaAprobacion() throws Exception {
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reservaPendiente()));

        mockMvc.perform(get("/cliente/reservas/17")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reporte recibido")))
                .andExpect(content().string(containsString("Recepción lo revisará")))
                .andExpect(content().string(containsString("id=\"reservation-qr\" hidden")))
                .andExpect(content().string(not(containsString(">Completar pago</a>"))));
    }

    @Test
    void clientePresentaQrYNoPuedeRegistrarSuPropioCheckIn() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CONFIRMADA);
        reserva.setTokenQr("qr-reserva-17");
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));

        mockMvc.perform(get("/cliente/reservas/17")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Código QR para check-in")))
                .andExpect(content().string(not(containsString("Realizar check-in"))));

        mockMvc.perform(post("/cliente/reservas/17/check-in")
                        .with(user("cliente@example.com").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void estadoDevuelveSoloElEstadoDeLaReservaPropia() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        reserva.setTokenQr("qr-token");
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));

        mockMvc.perform(get("/cliente/reservas/17/estado")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CHECKED_IN"))
                .andExpect(jsonPath("$.qrDisponible").value(true));
    }

    @Test
    void roomServiceSeOfreceAlClienteTrasElCheckInDeRecepcion() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        reserva.setTokenQr("qr-reserva-17");
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));

        mockMvc.perform(get("/cliente/reservas/17")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/menu-suite?token=qr-reserva-17\">Pedir room service</a>")))
                .andExpect(content().string(containsString(
                        "href=\"/cliente/reservas/17/extensiones/nueva\">Solicitar tiempo extra</a>")));
    }

    @Test
    void misReservasOfreceExtensionSoloDuranteCheckInEnDemo() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        when(reservaService.listarReservasCliente("cliente@example.com"))
                .thenReturn(List.of(reserva));

        mockMvc.perform(get("/cliente/reservas")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/cliente/reservas/17/extensiones/nueva\">")));
    }

    @Test
    void extensionNoSeAbreAntesDelCheckInDeRecepcion() throws Exception {
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reservaPendiente()));

        mockMvc.perform(get("/cliente/reservas/17/extensiones/nueva")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void pagoMuestraCamposDeTarjetaYYapeEnCualquierPerfil() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setDuracionHoras(new BigDecimal("2.00"));
        reserva.setMontoTotal(new BigDecimal("62.50"));
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));

        mockMvc.perform(get("/cliente/reservas/17/pago")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(view().name("cliente/reserva-pago"))
                .andExpect(content().string(containsString("Tiempo para completar")))
                .andExpect(content().string(containsString("Elige un método")))
                .andExpect(content().string(containsString("Yape")))
                .andExpect(content().string(not(containsString("Modo demostración"))))
                .andExpect(content().string(containsString("MM/AA")))
                .andExpect(content().string(containsString("Código de aprobación")))
                .andExpect(content().string(containsString("id=\"saved-cards-area\"")))
                .andExpect(content().string(containsString("id=\"remember-card\"")))
                .andExpect(content().string(not(containsString("Nombre para guardar"))))
                .andExpect(content().string(containsString("id=\"card-number\"")))
                .andExpect(content().string(containsString("id=\"toggle-cvv\"")))
                .andExpect(content().string(containsString("id=\"yape-phone\"")))
                .andExpect(content().string(containsString("id=\"yape-reference\"")))
                .andExpect(content().string(containsString("<dt>Duración</dt><dd>2 horas</dd>")))
                .andExpect(content().string(containsString("S/ 62.50")))
                .andExpect(content().string(not(containsString("name=\"card-number\""))))
                .andExpect(content().string(not(containsString("name=\"cardholder\""))))
                .andExpect(content().string(not(containsString("name=\"card-expiry\""))))
                .andExpect(content().string(not(containsString("name=\"card-cvv\""))))
                .andExpect(content().string(not(containsString("name=\"yape-phone\""))))
                .andExpect(content().string(not(containsString("Formato peruano"))))
                .andExpect(content().string(not(containsString("Referencia de 6 dígitos"))))
                .andExpect(content().string(not(containsString("name=\"yape-phone\""))))
                .andExpect(content().string(containsString("name=\"referenciaOperacion\"")));
    }

    @Test
    void pagoRechazaCodigoDeAprobacionQueNoTieneSeisDigitos() throws Exception {
        mockMvc.perform(post("/cliente/reservas/17/pagar")
                        .param("metodoPago", "YAPE")
                        .param("referenciaOperacion", "12345")
                        .with(user("cliente@example.com").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("errorReserva",
                        "El código de aprobación debe tener exactamente 6 dígitos."));

        verifyNoInteractions(reservaService);
    }

    @Test
    void pagoSolicitaValidacionDeRecepcionSinConfirmarseAutomaticamente() throws Exception {
        mockMvc.perform(post("/cliente/reservas/17/pagar")
                        .param("metodoPago", "YAPE")
                        .param("referenciaOperacion", "123456")
                        .with(user("cliente@example.com").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(view().name("redirect:/cliente/reservas/17"));

        verify(reservaService).registrarMetodoPagoReserva(
                "cliente@example.com", 17L, MetodoPagoReserva.YAPE, "123456");
        verify(reservaService, never()).simularPagoReserva(
                "cliente@example.com", 17L, MetodoPagoReserva.YAPE);
    }

    @Test
    void endpointDeDisponibilidadDevuelveIdsParaLaDuracionElegida() throws Exception {
        when(reservaService.listarModalidades()).thenReturn(List.of(
                ModalidadTurno.builder().id(5).duracionHoras(new BigDecimal("4.00")).build()));
        when(reservaService.listarHabitacionesDisponibles(
                3, LocalDateTime.of(2099, 6, 15, 18, 0),
                LocalDateTime.of(2099, 6, 15, 22, 0))).thenReturn(Set.of(27, 28));

        mockMvc.perform(get("/cliente/reservas/disponibilidad")
                        .param("tipoHabitacionId", "3")
                        .param("fechaReserva", "2099-06-15")
                        .param("horaInicio", "18:00")
                        .param("modalidadId", "5")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(content().string(containsString("27")))
                .andExpect(content().string(containsString("28")));
    }

    @Test
    void endpointDeDisponibilidadAceptaDuracionPersonalizada() throws Exception {
        when(reservaService.listarHabitacionesDisponibles(
                3, LocalDateTime.of(2099, 6, 15, 18, 0),
                LocalDateTime.of(2099, 6, 15, 23, 0))).thenReturn(Set.of(27));

        mockMvc.perform(get("/cliente/reservas/disponibilidad")
                        .param("tipoHabitacionId", "3")
                        .param("fechaReserva", "2099-06-15")
                        .param("horaInicio", "18:00")
                        .param("horasPersonalizadas", "5")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("27")));
    }

    @Test
    void calendarioDeClienteDevuelveEstadoPorCadaHora() throws Exception {
        when(reservaService.consultarHorarioHabitacion(3, 27, LocalDate.of(2099, 6, 15)))
                .thenReturn(new HorarioHabitacionResponseDTO(27, "509",
                        LocalDate.of(2099, 6, 15),
                        List.of(new HorarioHabitacionResponseDTO.FranjaHoraria(18, "OCUPADA"))));

        mockMvc.perform(get("/cliente/reservas/ocupacion-horaria")
                        .param("tipoHabitacionId", "3")
                        .param("habitacionId", "27")
                        .param("fechaReserva", "2099-06-15")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("509"))
                .andExpect(jsonPath("$.horas[0].estado").value("OCUPADA"));
    }

    @Test
    void extensionDeEstadiaMuestraDuracionesDisponibles() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));
        when(reservaService.listarModalidades()).thenReturn(List.of(
                ModalidadTurno.builder()
                        .id(5)
                        .nombreTurno("4 horas")
                        .duracionHoras(new BigDecimal("4.00"))
                        .build()));

        mockMvc.perform(get("/cliente/reservas/17/extensiones/nueva")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(view().name("cliente/extension-reserva"))
                .andExpect(content().string(containsString("¿Quieres más tiempo?")))
                .andExpect(content().string(containsString("4 horas")))
                .andExpect(content().string(containsString("Escoge las horas")))
                .andExpect(content().string(containsString("max=\"72\"")))
                .andExpect(content().string(containsString(
                        "data-disponibilidad-url=\"/cliente/reservas/17/extensiones/disponibilidad\"")));
    }

    @Test
    void disponibilidadDeExtensionDevuelveHorarioYPrecioEstimado() throws Exception {
        ReservaEstadia reserva = reservaPendiente();
        reserva.setEstadoReserva(EstadoReserva.CHECKED_IN);
        when(reservaService.buscarReservaCliente(17L, "cliente@example.com"))
                .thenReturn(Optional.of(reserva));
        when(reservaService.consultarDisponibilidadExtension(
                "cliente@example.com", 17L, null, 3))
                .thenReturn(new ExtensionDisponibilidadResponseDTO(true,
                        LocalDateTime.of(2099, 6, 15, 22, 0),
                        LocalDateTime.of(2099, 6, 16, 1, 0),
                        new BigDecimal("60.00"), "Disponible"));

        mockMvc.perform(get("/cliente/reservas/17/extensiones/disponibilidad")
                        .param("modalidadId", "personalizada")
                        .param("horasPersonalizadas", "3")
                        .with(user("cliente@example.com").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.precioEstimado").value(60.00))
                .andExpect(jsonPath("$.fechaFin").value("2099-06-16T01:00:00"));
    }

    @Test
    void clientePuedeSolicitarUnaExtensionPersonalizada() throws Exception {
        ExtensionEstadia extension = ExtensionEstadia.builder().id(31L).build();
        when(reservaService.crearExtensionPersonalizada("cliente@example.com", 17L, 5))
                .thenReturn(extension);

        mockMvc.perform(post("/cliente/reservas/17/extensiones")
                        .param("modalidadId", "personalizada")
                        .param("horasPersonalizadas", "5")
                        .with(user("cliente@example.com").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(view().name("redirect:/cliente/reservas/extensiones/31/pago"));
    }

    @Test
    void recepcionPuedeVerLaBandejaDeReservasYCheckIn() throws Exception {
        when(reservaService.listarReservasPendientes()).thenReturn(List.of());
        when(reservaService.listarReservasPendientesCheckIn()).thenReturn(List.of());

        mockMvc.perform(get("/recepcion/reservas")
                        .with(user("recepcion").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(view().name("recepcion/reservas-pendientes"))
                .andExpect(content().string(containsString("employee-portal")))
                .andExpect(content().string(containsString("Solicitudes por validar")))
                .andExpect(content().string(containsString("Validar QR de check-in")))
                .andExpect(content().string(containsString("Escanear con cámara")))
                .andExpect(content().string(containsString("Validar reservas")))
                .andExpect(content().string(containsString("reservas-toasts")))
                .andExpect(content().string(containsString("aria-current=\"page\"")));
    }

    @Test
    void inicioCargaCatalogoDinamicoYEnlaceDeReserva() throws Exception {
        TipoHabitacion tipo = tipoHabitacion();
        when(reservaService.listarTiposHabitacion()).thenReturn(List.of(tipo));
        when(reservaService.listarTarifas()).thenReturn(List.of(
                TarifaHabitacion.builder()
                        .id(new TarifaHabitacionPK(3, 5))
                        .precioEstadiaBase(new BigDecimal("120.00"))
                        .vigenciaDesde(LocalDate.now().minusDays(1))
                        .vigenciaHasta(LocalDate.now().plusDays(1))
                        .build()));

        mockMvc.perform(get("/inicio")
                        .with(user("recepcion").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Validar reservas")))
                .andExpect(content().string(containsString("Modo demo")))
                .andExpect(content().string(containsString("Suite Galaxia")))
                .andExpect(content().string(containsString("data-price=\"120.00\"")))
                .andExpect(content().string(containsString("/cliente/reservas/nueva?tipoId=3")));
    }

    private void configurarFormulario(TipoHabitacion tipo) {
        when(reservaService.listarTiposHabitacion()).thenReturn(List.of(tipo));
        when(reservaService.listarModalidades()).thenReturn(List.of(
                ModalidadTurno.builder()
                        .id(5)
                        .nombreTurno("4 horas")
                        .duracionHoras(new BigDecimal("4.00"))
                        .horaInicioFija(LocalTime.of(18, 0))
                        .horaFinFija(LocalTime.of(22, 0))
                        .permiteAmanecida(false)
                        .build()));
        when(reservaService.listarHabitacionesPorTipo(3)).thenReturn(List.of(
                Habitacion.builder()
                        .id(27)
                        .tipoHabitacion(tipo)
                        .numHabitacion("509")
                        .estadoRack("LIBRE")
                        .build()));
        when(reservaService.listarHabitacionesDisponibles(
                eq(3), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Set.of(27));
        when(reservaService.listarTarifas()).thenReturn(List.of());
    }

    private TipoHabitacion tipoHabitacion() {
        return TipoHabitacion.builder()
                .id(3)
                .codTipo("GALAXIA")
                .nombreTematico("Suite Galaxia")
                .descripcionTematica("Vista estelar")
                .galeriaFotos("/img/suite-galaxia.webp")
                .capacidadMaxima((short) 2)
                .build();
    }

    private ReservaEstadia reservaPendiente() {
        return ReservaEstadia.builder()
                .id(17L)
                .cliente(Cliente.builder().correoElectronico("cliente@example.com").build())
                .tipoHabitacion(TipoHabitacion.builder().nombreTematico("Suite Galaxia").build())
                .habitacion(Habitacion.builder().numHabitacion("509").build())
                .modalidadTurno(ModalidadTurno.builder().nombreTurno("4 horas").build())
                .fechaInicio(LocalDateTime.of(2099, 6, 15, 18, 0))
                .fechaFin(LocalDateTime.of(2099, 6, 15, 22, 0))
                .cantidadPersonas(2)
                .montoTotal(new BigDecimal("125.00"))
                .metodoPago(MetodoPagoReserva.YAPE)
                .estadoReserva(EstadoReserva.PENDIENTE_PAGO)
                .reservaTemporalHasta(OffsetDateTime.now().plusMinutes(5))
                .build();
    }
}
