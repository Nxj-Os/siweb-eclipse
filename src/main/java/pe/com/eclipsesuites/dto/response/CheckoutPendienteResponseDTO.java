package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Estadía en curso mostrada en el panel de check-out de recepción.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutPendienteResponseDTO {

    private Long reservaId;
    private String suite;
    private String huesped;
    private String tipo;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaFin;

    /** La fecha fin ya pasó: el huésped debe retirarse. */
    private boolean vencida;
}
