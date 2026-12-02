package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.response.CheckoutDetalleResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutPendienteResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.IReservaService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CheckoutController.class)
@Import(SecurityConfig.class)
class CheckoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IReservaService reservaService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    private CheckoutPendienteResponseDTO salida(boolean vencida) {
        return CheckoutPendienteResponseDTO.builder()
                .reservaId(11L)
                .suite("401")
                .huesped("Ana Torres")
                .tipo("Suite Panorámica")
                .fechaInicio(LocalDateTime.now().minusHours(1))
                .fechaFin(vencida ? LocalDateTime.now().minusMinutes(10)
                        : LocalDateTime.now().plusHours(2))
                .vencida(vencida)
                .build();
    }

    @Test
    void checkout_sinSesionRedirigeALogin() throws Exception {
        mockMvc.perform(get("/empleado/api/checkout"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void checkout_roomserviceNoTieneAcceso() throws Exception {
        mockMvc.perform(get("/empleado/api/checkout")
                        .with(user("miguel").roles("ROOMSERVICE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void checkout_recepcionVeResumenYSalidas() throws Exception {
        when(reservaService.listarCheckOutPendientes())
                .thenReturn(List.of(salida(true), salida(false)));

        mockMvc.perform(get("/empleado/api/checkout")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.salidas").value(2))
                .andExpect(jsonPath("$.resumen.vencidas").value(1))
                .andExpect(jsonPath("$.resumen.enEstadia").value(1))
                .andExpect(jsonPath("$.salidas[0].suite").value("401"))
                .andExpect(jsonPath("$.salidas[0].huesped").value("Ana Torres"))
                .andExpect(jsonPath("$.salidas[0].vencida").value(true));
    }

    @Test
    void checkout_verNotificacionMuestraDetalleHistorico() throws Exception {
        when(reservaService.obtenerDetalleCheckOut(12L))
                .thenReturn(CheckoutDetalleResponseDTO.builder()
                        .reservaId(12L)
                        .suite("202")
                        .huesped("Ana Torres")
                        .tipo("Suite Básica")
                        .fechaInicio(LocalDateTime.now().minusDays(1))
                        .fechaFin(LocalDateTime.now())
                        .fechaCheckOut(LocalDateTime.now())
                        .estadoReserva("CHECKED_OUT")
                        .vencida(true)
                        .puedeProcesar(false)
                        .build());

        mockMvc.perform(get("/empleado/api/checkout/12")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservaId").value(12))
                .andExpect(jsonPath("$.suite").value("202"))
                .andExpect(jsonPath("$.estadoReserva").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.puedeProcesar").value(false));
    }

    @Test
    void checkout_procesarSalidaManual() throws Exception {
        when(reservaService.registrarCheckOut(eq(11L), eq("lucia")))
                .thenReturn(CheckoutResultadoResponseDTO.builder()
                        .reservaId(11L)
                        .suite("401")
                        .estado("Check-out realizado")
                        .fechaCheckOut(LocalDateTime.now())
                        .build());

        mockMvc.perform(post("/empleado/api/checkout/11")
                        .with(user("lucia").roles("RECEPCION"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservaId").value(11))
                .andExpect(jsonPath("$.suite").value("401"))
                .andExpect(jsonPath("$.estado").value("Check-out realizado"));
    }

    @Test
    void checkout_estadoInvalidoRetorna409() throws Exception {
        when(reservaService.registrarCheckOut(anyLong(), eq("lucia")))
                .thenThrow(new IllegalStateException(
                        "Solo se puede hacer check-out de una estadía en curso."));

        mockMvc.perform(post("/empleado/api/checkout/11")
                        .with(user("lucia").roles("RECEPCION"))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje")
                        .value("Solo se puede hacer check-out de una estadía en curso."));
    }
}
