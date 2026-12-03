package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ReservaEstadiaRepository;
import pe.com.eclipsesuites.entity.Cliente;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.ReservaEstadia;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.IReservaService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmpleadoHabitacionesApiController.class)
@Import(SecurityConfig.class)
class EmpleadoHabitacionesApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HabitacionRepository habitacionRepository;

    @MockitoBean
    private ReservaEstadiaRepository reservaEstadiaRepository;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    @MockitoBean
    private IReservaService reservaService;

    private Habitacion habitacion(int id, String numero, String estadoRack) {
        return Habitacion.builder()
                .id(id)
                .numHabitacion(numero)
                .piso((short) 3)
                .estadoRack(estadoRack)
                .tipoHabitacion(TipoHabitacion.builder().id(1).nombreTematico("Suite Galaxia")
                        .galeriaFotos("/img/suite-galaxia.webp").build())
                .build();
    }

    private Habitacion habitacionSinFoto(int id, String numero, String galeria) {
        return Habitacion.builder()
                .id(id)
                .numHabitacion(numero)
                .piso((short) 1)
                .estadoRack("LIBRE")
                .tipoHabitacion(TipoHabitacion.builder().id(2).nombreTematico("Suite Eclipse Demo")
                        .galeriaFotos(galeria).build())
                .build();
    }

    private ReservaEstadia reservaOcupada(long id, Habitacion habitacion,
                                           LocalDateTime inicio, LocalDateTime fin) {
        return ReservaEstadia.builder()
                .id(id)
                .cliente(Cliente.builder().nombre("Ana").apellido("Torres").build())
                .tipoHabitacion(TipoHabitacion.builder().id(1).nombreTematico("Suite Galaxia").build())
                .habitacion(habitacion)
                .fechaInicio(inicio)
                .fechaFin(fin)
                .estadoReserva(EstadoReserva.CHECKED_IN)
                .build();
    }

    @Test
    void listar_retornaHabitacionesOrdenadas() throws Exception {
        when(habitacionRepository.findAll()).thenReturn(List.of(
                habitacion(2, "302", "LIBRE"),
                habitacion(1, "301", "OCUPADA")));

        mockMvc.perform(get("/empleado/api/habitaciones")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].numero").value("301"))
                .andExpect(jsonPath("$[0].estado").value("OCUPADA"))
                .andExpect(jsonPath("$[0].imagen").value("/img/suite-galaxia.webp"))
                .andExpect(jsonPath("$[1].numero").value("302"));
    }

    @Test
    void listar_usaUnaImagenDelCatalogoCuandoLaSuiteNoTieneFotos() throws Exception {
        when(habitacionRepository.findAll()).thenReturn(List.of(
                habitacionSinFoto(1, "101", "[]"),
                habitacionSinFoto(2, "102", "  "),
                habitacion(3, "103", "LIBRE")));

        mockMvc.perform(get("/empleado/api/habitaciones")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].imagen").value("/img/habitaciones/suite-basica.webp"))
                .andExpect(jsonPath("$[1].imagen").value("/img/habitaciones/suite-basica.webp"))
                .andExpect(jsonPath("$[2].imagen").value("/img/suite-galaxia.webp"));
    }

    @Test
    void calendario_retornaUnaCeldaPorDiaConLaReserva() throws Exception {
        Habitacion suite = habitacion(1, "301", "LIBRE");
        when(habitacionRepository.findAll()).thenReturn(List.of(suite));
        when(reservaEstadiaRepository.buscarSolapadasEntre(anyCollection(), any(), any()))
                .thenReturn(List.of(reservaOcupada(12L, suite,
                        LocalDateTime.of(2026, 12, 5, 10, 0),
                        LocalDateTime.of(2026, 12, 8, 10, 0))));

        mockMvc.perform(get("/empleado/api/habitaciones/calendario")
                        .param("anio", "2026").param("mes", "12")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").value(2026))
                .andExpect(jsonPath("$.mes").value(12))
                .andExpect(jsonPath("$.dias").value(31))
                .andExpect(jsonPath("$.habitaciones.length()").value(1))
                .andExpect(jsonPath("$.habitaciones[0].numero").value("301"))
                .andExpect(jsonPath("$.habitaciones[0].dias.length()").value(31))
                .andExpect(jsonPath("$.habitaciones[0].dias[0].estado").value("LIBRE"))
                .andExpect(jsonPath("$.habitaciones[0].dias[4].estado").value("OCUPADA"))
                .andExpect(jsonPath("$.habitaciones[0].dias[4].reservaId").value(12))
                .andExpect(jsonPath("$.habitaciones[0].dias[4].huesped").value("Ana Torres"))
                .andExpect(jsonPath("$.habitaciones[0].dias[7].estado").value("OCUPADA"))
                .andExpect(jsonPath("$.habitaciones[0].dias[8].estado").value("LIBRE"));
    }

    @Test
    void ocupacion_retornaElIntervaloExactoDeLaHabitacion() throws Exception {
        Habitacion suite = habitacion(1, "301", "OCUPADA");
        when(habitacionRepository.findById(1)).thenReturn(Optional.of(suite));
        when(reservaEstadiaRepository.buscarOcupacionDeHabitacion(anyInt(), anyCollection(), any(), any()))
                .thenReturn(List.of(reservaOcupada(12L, suite,
                        LocalDateTime.of(2026, 12, 5, 10, 0),
                        LocalDateTime.of(2026, 12, 5, 14, 0))));

        mockMvc.perform(get("/empleado/api/habitaciones/1/ocupacion")
                        .param("anio", "2026").param("mes", "12")
                        .with(user("lucia").roles("RECEPCION"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("301"))
                .andExpect(jsonPath("$.reservas.length()").value(1))
                .andExpect(jsonPath("$.reservas[0].id").value(12))
                .andExpect(jsonPath("$.reservas[0].inicio").value("2026-12-05T10:00"))
                .andExpect(jsonPath("$.reservas[0].fin").value("2026-12-05T14:00"))
                .andExpect(jsonPath("$.reservas[0].estado").value("CHECKED_IN"))
                .andExpect(jsonPath("$.reservas[0].huesped").value("Ana Torres"));
    }

    @Test
    void checkInDesdeRackSoloEstaDisponibleParaRecepcion() throws Exception {
        Habitacion suite = habitacion(1, "301", "OCUPADA");
        ReservaEstadia reserva = reservaOcupada(12L, suite,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 14, 0));
        when(reservaService.registrarCheckInRecepcion(12L, 1)).thenReturn(reserva);

        mockMvc.perform(post("/empleado/api/habitaciones/1/reservas/12/check-in")
                        .with(user("lucia").roles("RECEPCION"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservaId").value(12))
                .andExpect(jsonPath("$.estado").value("CHECKED_IN"));
    }

    @Test
    void checkInDesdeRackDeniegaRoomService() throws Exception {
        mockMvc.perform(post("/empleado/api/habitaciones/1/reservas/12/check-in")
                        .with(user("luis").roles("ROOMSERVICE"))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reservaService);
    }

    @Test
    void ocupacion_habitacionInexistenteRetorna404() throws Exception {
        when(habitacionRepository.findById(999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/empleado/api/habitaciones/999/ocupacion")
                        .param("anio", "2026").param("mes", "12")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isNotFound());

        verifyNoInteractions(reservaEstadiaRepository);
    }

    @Test
    void calendario_mesInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/empleado/api/habitaciones/calendario")
                        .param("anio", "2026").param("mes", "13")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(habitacionRepository, reservaEstadiaRepository);
    }

    @Test
    void calendario_sinSesionRedirigeALogin() throws Exception {
        mockMvc.perform(get("/empleado/api/habitaciones/calendario")
                        .param("anio", "2026").param("mes", "12"))
                .andExpect(status().is3xxRedirection());

        verifyNoInteractions(habitacionRepository, reservaEstadiaRepository);
    }

    @Test
    void calendario_clienteNoTienePermiso() throws Exception {
        mockMvc.perform(get("/empleado/api/habitaciones/calendario")
                        .param("anio", "2026").param("mes", "12")
                        .with(user("ana@example.com").roles("CLIENTE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(habitacionRepository, reservaEstadiaRepository);
    }

    @Test
    void calendario_recepcionTieneAcceso() throws Exception {
        when(habitacionRepository.findAll()).thenReturn(List.of());
        when(reservaEstadiaRepository.buscarSolapadasEntre(anyCollection(), any(), any()))
                .thenReturn(List.of());

        mockMvc.perform(get("/empleado/api/habitaciones/calendario")
                        .param("anio", "2026").param("mes", "1")
                        .with(user("lucia").roles("RECEPCION")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias").value(31))
                .andExpect(jsonPath("$.habitaciones.length()").value(0));
    }
}
