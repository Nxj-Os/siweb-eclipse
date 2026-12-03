package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AveriaResponseDTO {

    private Long id;
    private String suite;
    private String tipo;
    private String tipoEtiqueta;
    private String descripcion;
    private String estado;
    private String estadoEtiqueta;
    private String reportadoPor;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaResolucion;
}
