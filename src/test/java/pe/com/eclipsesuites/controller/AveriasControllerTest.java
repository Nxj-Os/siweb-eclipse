package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.request.AveriaRequestDTO;
import pe.com.eclipsesuites.dto.response.AveriaResponseDTO;
import pe.com.eclipsesuites.entity.TipoAveria;
import pe.com.eclipsesuites.service.IAveriaService;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AveriasController.class)
@Import(SecurityConfig.class)
class AveriasControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IAveriaService averiaService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    private AveriaResponseDTO averia(long id, String estado, String etiqueta) {
        return AveriaResponseDTO.builder()
                .id(id)
                .suite("401")
                .tipo("AGUA")
                .tipoEtiqueta("Agua")
                .descripcion("Fuga en el baño")
                .estado(estado)
                .estadoEtiqueta(etiqueta)
                .reportadoPor("recepcion1")
                .fechaCreacion(LocalDateTime.now().minusMinutes(10))
                .build();
    }

    @Test
    void averias_sinSesionRedirigeALogin() throws Exception {
        mockMvc.perform(get("/empleado/api/averias"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void averias_limpiezaVeResumenYLista() throws Exception {
        AveriaResponseDTO resuelta = averia(3L, "RESUELTA", "Resuelta");
        resuelta.setFechaResolucion(LocalDateTime.now());
        when(averiaService.listarTodas()).thenReturn(List.of(
                averia(1L, "PENDIENTE", "Pendiente"),
                averia(2L, "EN_PROCESO", "En proceso"),
                resuelta));

        mockMvc.perform(get("/empleado/api/averias")
                        .with(user("carla").roles("LIMPIEZA"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.abiertas").value(1))
                .andExpect(jsonPath("$.resumen.enProceso").value(1))
                .andExpect(jsonPath("$.resumen.resueltasHoy").value(1))
                .andExpect(jsonPath("$.averias.length()").value(3))
                .andExpect(jsonPath("$.averias[0].tipoEtiqueta").value("Agua"));
    }

    @Test
    void averias_crearReporte() throws Exception {
        when(averiaService.crear(any(AveriaRequestDTO.class), eq("recepcion1")))
                .thenReturn(averia(9L, "PENDIENTE", "Pendiente"));

        mockMvc.perform(post("/empleado/api/averias")
                        .with(user("recepcion1").roles("RECEPCION"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"habitacionId": 27, "tipo": "AGUA", "descripcion": "Fuga en el baño"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    void averias_datosInvalidosRetorna400() throws Exception {
        mockMvc.perform(post("/empleado/api/averias")
                        .with(user("recepcion1").roles("RECEPCION"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"habitacionId": null, "tipo": null, "descripcion": ""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void averias_atenderYResolver() throws Exception {
        when(averiaService.atender(5L))
                .thenReturn(averia(5L, "EN_PROCESO", "En proceso"));
        when(averiaService.resolver(5L))
                .thenReturn(averia(5L, "RESUELTA", "Resuelta"));

        mockMvc.perform(post("/empleado/api/averias/5/atender")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"));

        mockMvc.perform(post("/empleado/api/averias/5/resolver")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RESUELTA"));
    }

    @Test
    void averias_transicionInvalidaRetorna409() throws Exception {
        when(averiaService.resolver(5L))
                .thenThrow(new IllegalStateException("La avería ya está resuelta."));

        mockMvc.perform(post("/empleado/api/averias/5/resolver")
                        .with(user("carla").roles("LIMPIEZA"))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La avería ya está resuelta."));
    }
}
