package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Orden de limpieza del turnaround: suite, estado y marcas de tiempo.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrdenLimpiezaResponseDTO {

    private Long ordenId;
    private String suite;
    /** Nombre del enum: PENDIENTE, EN_CURSO o FINALIZADA. */
    private String estado;
    /** Texto para la interfaz: "Pendiente", "En curso", "Finalizada". */
    private String estadoEtiqueta;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaFinalizacion;
    private Long reservaId;
    private String creadoPor;
}
