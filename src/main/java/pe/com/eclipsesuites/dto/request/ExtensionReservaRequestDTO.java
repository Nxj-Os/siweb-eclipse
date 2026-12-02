package pe.com.eclipsesuites.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class ExtensionReservaRequestDTO {

    @NotBlank(message = "Selecciona la duración adicional.")
    @Pattern(regexp = "(?:[1-9][0-9]*|personalizada)",
            message = "La duración seleccionada no es válida.")
    private String modalidadId;

    @Min(value = 1, message = "La duración mínima es de una hora.")
    @Max(value = 72, message = "La duración máxima es de 72 horas.")
    private Integer horasPersonalizadas;
}
