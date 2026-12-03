package pe.com.eclipsesuites.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExtensionDisponibilidadResponseDTO(
        boolean disponible,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        BigDecimal precioEstimado,
        String mensaje) {
}
