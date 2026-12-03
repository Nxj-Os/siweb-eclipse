package pe.com.eclipsesuites.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConsultaDniRequestDTO(
        @NotBlank(message = "El tipo de documento es obligatorio")
        @Pattern(regexp = "^DNI$", message = "La consulta solo está disponible para DNI")
        String tipoDocumento,

        @NotBlank(message = "El país emisor es obligatorio")
        @Pattern(regexp = "^PER$", message = "La consulta solo está disponible para DNI emitidos en Perú")
        String paisEmisionDoc,

        @NotBlank(message = "El número de DNI es obligatorio")
        @Pattern(regexp = "^\\d{8}$", message = "El DNI debe tener exactamente 8 dígitos")
        String numeroDocumento
) {
}
