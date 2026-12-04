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
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@WebMvcTest(AuthPageController.class)
@Import(SecurityConfig.class)
class AuthPageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    @Test
    void loginCliente_renderizaFormularioDeCorreo() throws Exception {
        mockMvc.perform(get("/login").param("tipo", "cliente"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Correo electrónico")))
                .andExpect(content().string(containsString("Crear una cuenta")));
    }

    @Test
    void loginSinTipo_porDefectoEsDeHuesped() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Correo electrónico")))
                .andExpect(content().string(containsString("Accede con el correo y la contraseña de tu cuenta.")));
    }

    @Test
    void reservaSinSesionRedirigeAlLoginDeCliente() throws Exception {
        mockMvc.perform(get("/cliente/reservas/nueva").param("tipoId", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/login?tipo=cliente")));
    }

    @Test
    void reservaConSesionDeEmpleadoRedirigeAlLoginDeClienteEnLugarDe403() throws Exception {
        mockMvc.perform(get("/cliente/reservas/nueva").param("tipoId", "3")
                        .with(user("recepcion").roles("RECEPCION")))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/login?tipo=cliente")));
    }

    @Test
    void loginEmpleado_renderizaFormularioDeUsuario() throws Exception {
        mockMvc.perform(get("/login").param("tipo", "empleado"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuario")))
                .andExpect(content().string(containsString("Accede con tus credenciales de empleado.")));
    }

    @Test
    void registro_renderizaFormularioCompleto() throws Exception {
        mockMvc.perform(get("/registro"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Crea tu cuenta")))
                .andExpect(content().string(containsString("confirmPassword")))
                .andExpect(content().string(containsString("confirmCorreoElectronico")))
                .andExpect(content().string(containsString("Datos personales")))
                .andExpect(content().string(containsString("Correo y contraseña")))
                .andExpect(content().string(containsString("Paso 1 de 2")))
                .andExpect(content().string(containsString("aceptaPoliticaPrivacidad")))
                .andExpect(content().string(containsString("registration-progress")));
    }

    @Test
    void registro_renderizaConsentimientoDobleYModalDeTerminos() throws Exception {
        mockMvc.perform(get("/registro"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aceptaTerminos")))
                .andExpect(content().string(containsString("He leído y acepto los Términos y Condiciones")))
                .andExpect(content().string(containsString(
                        "Política de Tratamiento de Datos Personales conforme a la")))
                .andExpect(content().string(containsString("Ley N° 29733")))
                .andExpect(content().string(containsString("D.S. N° 003-2013-JUS")))
                .andExpect(content().string(containsString("Leer documento completo")))
                .andExpect(content().string(containsString("terms-modal")))
                .andExpect(content().string(containsString("role=\"dialog\"")))
                .andExpect(content().string(containsString("aria-modal=\"true\"")))
                .andExpect(content().string(containsString("Derechos ARCO")))
                .andExpect(content().string(containsString("Entendido")));
    }
}