package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(EmpleadoFrontendController.class)
@Import(SecurityConfig.class)
class EmpleadoFrontendControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    @Test
    void roomserviceUsaElPanelDeComandasDelEmpleado() throws Exception {
        mockMvc.perform(get("/empleado/roomservice")
                        .with(user("luis").roles("ROOMSERVICE")))
                .andExpect(status().isOk())
                .andExpect(view().name("roomservice/comandas"))
                .andExpect(content().string(containsString("comandas-tbody")))
                .andExpect(content().string(containsString(
                        "class=\"employee-portal employee-roomservice\"")))
                .andExpect(content().string(containsString("Room Service")))
                .andExpect(content().string(not(containsString("Más operaciones"))))
                .andExpect(content().string(not(containsString("bottom-nav"))));
    }

    @Test
    void roomserviceMuestraElRolAutenticadoEnLaCabecera() throws Exception {
        mockMvc.perform(get("/empleado/roomservice")
                        .with(user("ana").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "class=\"user-icon\" aria-hidden=\"true\"><span>A</span>")))
                .andExpect(content().string(containsString("Admin</span>")))
                .andExpect(content().string(not(containsString("<b>Empleado</b>"))));
    }

    @Test
    void recepcionPuedeAbrirElPanelDeRoomService() throws Exception {
        mockMvc.perform(get("/empleado/roomservice")
                        .with(user("rosa").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(view().name("roomservice/comandas"))
                .andExpect(content().string(containsString("comandas-tbody")))
                .andExpect(content().string(containsString("Más operaciones")));
    }

    @Test
    void limpiezaVeSoloSusHerramientasSinMasOperaciones() throws Exception {
        mockMvc.perform(get("/empleado/limpieza")
                        .with(user("elena").roles("LIMPIEZA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Limpieza móvil")))
                .andExpect(content().string(containsString("Reportar Averías")))
                .andExpect(content().string(not(containsString("Más operaciones"))))
                .andExpect(content().string(not(containsString(">Room Service</a>"))));
    }

    @Test
    void roomserviceVeSoloSuModuloSinMasOperaciones() throws Exception {
        mockMvc.perform(get("/empleado/roomservice")
                        .with(user("luis").roles("ROOMSERVICE")))
                .andExpect(status().isOk())
                        .andExpect(content().string(containsString("aria-current=\"page\"")))
                        .andExpect(content().string(containsString("Room Service</a>")))
                .andExpect(content().string(not(containsString("Más operaciones"))))
                .andExpect(content().string(not(containsString("Limpieza móvil"))))
                .andExpect(content().string(not(containsString("Rack y Recepción"))));
    }

    @Test
    void roomserviceExigeRolDeEmpleado() throws Exception {
        mockMvc.perform(get("/empleado/roomservice"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void rackMuestraOcupacionDentroDelDetalleDeHabitacion() throws Exception {
        mockMvc.perform(get("/empleado/recepcion")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("room-detail-dialog")))
                .andExpect(content().string(containsString("room-occupancy-grid")))
                .andExpect(content().string(not(containsString("Calendario de ocupación"))));
    }

    @Test
    void cartaDelHuespedNoSeSirveDesdeElDashboardDelEmpleado() throws Exception {
        mockMvc.perform(get("/empleado/roomservice")
                        .with(user("luis").roles("ROOMSERVICE")))
                .andExpect(content().string(not(containsString("mode-carrito"))))
                .andExpect(content().string(not(containsString("btn-solicitar"))));
    }
}
