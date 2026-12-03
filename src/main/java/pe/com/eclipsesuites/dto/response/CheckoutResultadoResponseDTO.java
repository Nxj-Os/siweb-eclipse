package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Confirmación de un check-out procesado (manual o automático).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutResultadoResponseDTO {

    private Long reservaId;
    private String suite;
    private String estado;
    private LocalDateTime fechaCheckOut;
}
