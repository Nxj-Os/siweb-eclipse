package pe.com.eclipsesuites.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ActualizarStockRequestDTO {

    @NotNull(message = "Indica el stock disponible.")
    @Min(value = 0, message = "El stock no puede ser negativo.")
    @Max(value = 100000, message = "El stock excede el máximo permitido.")
    private Integer stockDisponible;
}
