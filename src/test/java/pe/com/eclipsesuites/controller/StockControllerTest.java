package pe.com.eclipsesuites.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.com.eclipsesuites.config.SecurityConfig;
import pe.com.eclipsesuites.dto.response.ProductoStockDTO;
import pe.com.eclipsesuites.service.IEmpleadoAuthService;
import pe.com.eclipsesuites.service.IStockService;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StockController.class)
@Import(SecurityConfig.class)
class StockControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IStockService stockService;

    @MockitoBean
    private IEmpleadoAuthService empleadoAuthService;

    private ProductoStockDTO producto(int stock) {
        return ProductoStockDTO.builder()
                .idProducto(10)
                .nombre("Hamburguesa clásica")
                .categoria("Platos fuertes")
                .precio(new BigDecimal("15.00"))
                .stockDisponible(stock)
                .stockBajo(stock > 0 && stock <= 5)
                .agotado(stock == 0)
                .build();
    }

    @Test
    void stock_sinSesionRedirigeALogin() throws Exception {
        mockMvc.perform(get("/empleado/api/roomservice/stock"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void stock_recepcionPuedeConsultarStockDeRoomService() throws Exception {
        mockMvc.perform(get("/empleado/api/roomservice/stock")
                        .with(user("rosa").roles("RECEPCION")))
                .andExpect(status().isOk());
    }

    @Test
    void stock_roomserviceConsultaLaCarta() throws Exception {
        when(stockService.listarStock()).thenReturn(List.of(producto(25)));

        mockMvc.perform(get("/empleado/api/roomservice/stock")
                        .with(user("luis").roles("ROOMSERVICE"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idProducto").value(10))
                .andExpect(jsonPath("$[0].stockDisponible").value(25))
                .andExpect(jsonPath("$[0].categoria").value("Platos fuertes"));
    }

    @Test
    void stock_actualizarExistencias() throws Exception {
        when(stockService.actualizarStock(eq(10), eq(3))).thenReturn(producto(3));

        mockMvc.perform(patch("/empleado/api/roomservice/stock/10")
                        .with(user("luis").roles("ROOMSERVICE"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stockDisponible": 3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockDisponible").value(3))
                .andExpect(jsonPath("$.stockBajo").value(true));
    }

    @Test
    void stock_cantidadNegativaRetorna400() throws Exception {
        mockMvc.perform(patch("/empleado/api/roomservice/stock/10")
                        .with(user("luis").roles("ROOMSERVICE"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stockDisponible": -1}
                                """))
                .andExpect(status().isBadRequest());
    }
}
