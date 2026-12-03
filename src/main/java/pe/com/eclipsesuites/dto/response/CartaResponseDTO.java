package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Carta de room service habilitada para una suite con check-in vigente:
 * categorías, productos con precio/stock y la única suite de entrega
 * autorizada para el huésped.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartaResponseDTO {

    private String numHabitacion;
    private List<String> suitesDisponibles;
    private List<CategoriaCartaDTO> categorias;
    private List<ProductoCartaDTO> productos;
}
