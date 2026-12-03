package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.response.ProductoStockDTO;

import java.util.List;

public interface IStockService {

    List<ProductoStockDTO> listarStock();

    ProductoStockDTO actualizarStock(Integer idProducto, Integer stockDisponible);
}
