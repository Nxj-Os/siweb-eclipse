package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Datos de una estadía para la vista rápida de check-out. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutDetalleResponseDTO {

    private Long reservaId;
    private String suite;
    private String huesped;
    private String tipo;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaFin;
    private LocalDateTime fechaCheckOut;
    private String estadoReserva;
    private boolean vencida;
    private boolean puedeProcesar;
}
