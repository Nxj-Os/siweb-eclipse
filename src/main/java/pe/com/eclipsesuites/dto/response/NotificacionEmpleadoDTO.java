package pe.com.eclipsesuites.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Aviso del tablero del empleado: mezcla las últimas reservas web con las
 * últimas comandas de room service para que recepción y room service vean
 * la actividad del hotel en un solo lado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificacionEmpleadoDTO {

    /** Clave estable para evitar repetir el mismo aviso en cada refresco. */
    private String id;
    /** RESERVA, CHECK_IN, CHECKOUT, COMANDA, LIMPIEZA o AVERIA. */
    private String tipo;
    private String titulo;
    private String detalle;
    /** Estado de la reserva, comanda, orden o avería. */
    private String estado;
    /** Fecha del evento (se serializa como arreglo de Jackson). */
    private java.time.LocalDateTime fecha;
    /** Ruta interna para abrir el detalle desde el botón “Ver”. */
    private String enlace;
}
