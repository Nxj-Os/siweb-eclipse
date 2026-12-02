package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.response.OrdenLimpiezaResponseDTO;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.ILimpiezaService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OperacionesController.class)
@Import(SecurityConfig.class)
class OperacionesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ILimpiezaService limpiezaService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    private OrdenLimpiezaResponseDTO orden(long id, String estado, String etiqueta) {
        return OrdenLimpiezaResponseDTO.builder()
                .ordenId(id)
                .suite("401")
                .estado(estado)
                .estadoEtiqueta(etiqueta)
                .fechaCreacion(LocalDateTime.now().minusMinutes(15))
                .creadoPor("recepcion1")
                .build();
    }

    @Test
    void limpieza_sinSesionRedirigeALogin() throws Exception {
        mockMvc.perform(get("/empleado/api/limpieza"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void limpieza_recepcionNoTieneAcceso() throws Exception {
        mockMvc.perform(get("/empleado/api/limpieza")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isForbidden());
    }

    @Test
    void limpieza_limpiezaVeResumenYOrdenes() throws Exception {
        when(limpiezaService.listarOrdenesActivas()).thenReturn(List.of(
                orden(1L, "PENDIENTE", "Pendiente"),
                orden(2L, "EN_CURSO", "En curso")));
        when(limpiezaService.listarFinalizadasHoy())
                .thenReturn(List.of(orden(3L, "FINALIZADA", "Finalizada")));

        mockMvc.perform(get("/empleado/api/limpieza")
                        .with(user("carla").roles("LIMPIEZA"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.pendientes").value(1))
                .andExpect(jsonPath("$.resumen.enCurso").value(1))
                .andExpect(jsonPath("$.resumen.finalizadasHoy").value(1))
                .andExpect(jsonPath("$.ordenes.length()").value(2))
                .andExpect(jsonPath("$.ordenes[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.ordenes[0].estadoEtiqueta").value("Pendiente"));
    }

    @Test
    void limpieza_iniciarOrden() throws Exception {
        when(limpiezaService.iniciarOrden(eq(5L)))
                .thenReturn(orden(5L, "EN_CURSO", "En curso"));

        mockMvc.perform(post("/empleado/api/limpieza/5/iniciar")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ordenId").value(5))
                .andExpect(jsonPath("$.estado").value("EN_CURSO"));
    }

    @Test
    void limpieza_finalizarOrden() throws Exception {
        OrdenLimpiezaResponseDTO finalizada = orden(5L, "FINALIZADA", "Finalizada");
        finalizada.setFechaFinalizacion(LocalDateTime.now());
        when(limpiezaService.finalizarOrden(eq(5L))).thenReturn(finalizada);

        mockMvc.perform(post("/empleado/api/limpieza/5/finalizar")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADA"))
                .andExpect(jsonPath("$.fechaFinalizacion").exists());
    }

    @Test
    void limpieza_transicionInvalidaRetorna409() throws Exception {
        when(limpiezaService.finalizarOrden(eq(5L)))
                .thenThrow(new IllegalStateException("Primero debes iniciar la limpieza."));

        mockMvc.perform(post("/empleado/api/limpieza/5/finalizar")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Primero debes iniciar la limpieza."));
    }
}
