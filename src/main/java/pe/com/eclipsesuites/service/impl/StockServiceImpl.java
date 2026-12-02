package pe.com.eclipsesuites.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.ProductoRepository;
import pe.com.eclipsesuites.dto.response.ProductoStockDTO;
import pe.com.eclipsesuites.entity.Producto;
import pe.com.eclipsesuites.service.IStockService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StockServiceImpl implements IStockService {

    private static final int UMBRAL_STOCK_BAJO = 5;

    private final ProductoRepository productoRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProductoStockDTO> listarStock() {
        return productoRepository.findAllConCategoria().stream()
                .map(this::vista)
                .toList();
    }

    @Override
    @Transactional
    public ProductoStockDTO actualizarStock(Integer idProducto, Integer stockDisponible) {
        Producto producto = productoRepository.findById(idProducto)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El producto no existe."));
        producto.setStockDisponible(stockDisponible);
        return vista(productoRepository.save(producto));
    }

    private ProductoStockDTO vista(Producto producto) {
        int stock = producto.getStockDisponible() == null ? 0 : producto.getStockDisponible();
        return ProductoStockDTO.builder()
                .idProducto(producto.getId())
                .nombre(producto.getNombre())
                .categoria(producto.getCategoria() == null
                        ? "Sin categoría" : producto.getCategoria().getNombreCategoria())
                .precio(producto.getPrecioUnitario())
                .stockDisponible(stock)
                .stockBajo(stock > 0 && stock <= UMBRAL_STOCK_BAJO)
                .agotado(stock == 0)
                .build();
    }
}
