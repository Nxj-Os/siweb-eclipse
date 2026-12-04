package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.response.ConsultaDniResponseDTO;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.impl.ApiPeruDniService;
import pe.com.eclipsesuites.service.impl.ConsultaDniRateLimiter;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConsultaDniController.class)
@Import(SecurityConfig.class)
class ConsultaDniControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiPeruDniService apiPeruDniService;

    @MockitoBean
    private ConsultaDniRateLimiter consultaDniRateLimiter;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    @Test
    void consultarDniSinEsperarAceptacionDePoliticaRetornaSoloNombresYApellidos() throws Exception {
        when(apiPeruDniService.estaConfigurado()).thenReturn(true);
        when(consultaDniRateLimiter.permitir("127.0.0.1")).thenReturn(true);
        when(apiPeruDniService.consultar("12345678"))
                .thenReturn(new ConsultaDniResponseDTO("ANA MARÍA", "ROJAS PÉREZ"));

        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"PER",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.nombre").value("ANA MARÍA"))
                .andExpect(jsonPath("$.apellido").value("ROJAS PÉREZ"))
                .andExpect(jsonPath("$.direccion").doesNotExist())
                .andExpect(jsonPath("$.numeroDocumento").doesNotExist());

        verify(apiPeruDniService).consultar("12345678");
    }

    @Test
    void consultarDniRechazaDocumentosQueNoSeanDniPeruano() throws Exception {
        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"CE","paisEmisionDoc":"PER",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.tipoDocumento").exists());

        verifyNoInteractions(apiPeruDniService, consultaDniRateLimiter);
    }

    @Test
    void consultarDniRechazaUnPaisEmisorDistintoDePeru() throws Exception {
        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"ARG",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.paisEmisionDoc").exists());

        verifyNoInteractions(apiPeruDniService, consultaDniRateLimiter);
    }

    @Test
    void consultarDniRechazaUnNumeroQueNoTengaOchoDigitos() throws Exception {
        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"PER",
                                "numeroDocumento":"1234567"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.numeroDocumento").exists());

        verifyNoInteractions(apiPeruDniService, consultaDniRateLimiter);
    }

    @Test
    void consultarDniSinClaveConfiguradaRespondeServicioNoDisponible() throws Exception {
        when(apiPeruDniService.estaConfigurado()).thenReturn(false);

        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"PER",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value(
                        "La consulta de DNI no está configurada. Puedes completar tus datos manualmente."));

        verifyNoInteractions(consultaDniRateLimiter);
    }

    @Test
    void consultarDniRespetaElLimiteDeConsultas() throws Exception {
        when(apiPeruDniService.estaConfigurado()).thenReturn(true);
        when(consultaDniRateLimiter.permitir("127.0.0.1")).thenReturn(false);

        mockMvc.perform(post("/api/auth/client/dni/lookup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"PER",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.mensaje").exists());

        verify(apiPeruDniService).estaConfigurado();
        verify(consultaDniRateLimiter).permitir("127.0.0.1");
        verify(apiPeruDniService, never()).consultar(anyString());
    }

    @Test
    void consultarDniSinTokenCsrfRechazaLaSolicitud() throws Exception {
        mockMvc.perform(post("/api/auth/client/dni/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoDocumento":"DNI","paisEmisionDoc":"PER",
                                "numeroDocumento":"12345678"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(apiPeruDniService, consultaDniRateLimiter);
    }
}
