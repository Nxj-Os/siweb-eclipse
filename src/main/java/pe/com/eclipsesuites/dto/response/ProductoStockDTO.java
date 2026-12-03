package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoStockDTO {

    private Integer idProducto;
    private String nombre;
    private String categoria;
    private BigDecimal precio;
    private Integer stockDisponible;
    private boolean stockBajo;
    private boolean agotado;
}
