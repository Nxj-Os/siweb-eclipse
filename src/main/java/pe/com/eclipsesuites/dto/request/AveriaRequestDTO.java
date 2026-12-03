package pe.com.eclipsesuites.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pe.com.eclipsesuites.entity.TipoAveria;

@Data
public class AveriaRequestDTO {

    @NotNull(message = "Selecciona una habitación.")
    private Integer habitacionId;

    @NotNull(message = "Selecciona el tipo de avería.")
    private TipoAveria tipo;

    @NotBlank(message = "Describe la avería.")
    @Size(max = 500, message = "La descripción no puede exceder 500 caracteres.")
    private String descripcion;
}
