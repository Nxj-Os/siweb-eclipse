package pe.com.eclipsesuites.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Cuerpo para crear un pedido de room service desde la suite.
 * El token identifica la habitación del check-in vigente. Si el cliente
 * está autenticado, el servidor liga el pedido a su propia estadía activa.
 * {@code metodoPago} es obligatorio: solo indica cómo pagará al recibir
 * (contraentrega); no procesa ningún cobro en línea.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CrearPedidoRequestDTO {

    /** Token vigente de la habitación (opcional para clientes autenticados). */
    private String token;

    /** Número de suite de entrega; se valida contra el check-in del cliente. */
    private String numHabitacion;

    /** EFECTIVO, TARJETA o YAPE: forma de pago al entregar el pedido. */
    @NotBlank(message = "Debes indicar el método de pago contraentrega")
    private String metodoPago;

    @NotEmpty(message = "El pedido debe incluir al menos un producto")
    private List<@Valid PedidoItemDTO> items;
}
