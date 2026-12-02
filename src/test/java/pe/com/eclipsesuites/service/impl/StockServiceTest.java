package pe.com.eclipsesuites.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.com.eclipsesuites.dao.ProductoRepository;
import pe.com.eclipsesuites.dto.response.ProductoStockDTO;
import pe.com.eclipsesuites.entity.CategoriaProducto;
import pe.com.eclipsesuites.entity.Producto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private StockServiceImpl stockService;

    private Producto producto(int id, String nombre, int stock) {
        return Producto.builder()
                .id(id)
                .categoria(CategoriaProducto.builder().id(1)
                        .nombreCategoria("Bebidas").build())
                .nombre(nombre)
                .precioUnitario(new BigDecimal("12.50"))
                .stockDisponible(stock)
                .build();
    }

    @Test
    void listarStockMarcaAgotadoYStockBajo() {
        when(productoRepository.findAllConCategoria()).thenReturn(List.of(
                producto(1, "Agua", 0),
                producto(2, "Café", 3),
                producto(3, "Jugo", 20)));

        List<ProductoStockDTO> stock = stockService.listarStock();

        assertEquals(3, stock.size());
        assertTrue(stock.get(0).isAgotado());
        assertFalse(stock.get(0).isStockBajo());
        assertTrue(stock.get(1).isStockBajo());
        assertFalse(stock.get(2).isStockBajo());
        assertEquals("Bebidas", stock.get(0).getCategoria());
    }

    @Test
    void actualizarStockGuardaLaNuevaCantidad() {
        Producto producto = producto(2, "Café", 3);
        when(productoRepository.findById(2)).thenReturn(Optional.of(producto));
        when(productoRepository.save(producto)).thenReturn(producto);

        ProductoStockDTO vista = stockService.actualizarStock(2, 40);

        assertEquals(40, vista.getStockDisponible());
        assertFalse(vista.isStockBajo());
        assertFalse(vista.isAgotado());
        verify(productoRepository).save(producto);
    }

    @Test
    void actualizarProductoInexistenteLanzaError() {
        when(productoRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> stockService.actualizarStock(99, 10));
    }
}
