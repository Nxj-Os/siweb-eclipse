package pe.com.eclipsesuites.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import pe.com.eclipsesuites.entity.MetodoPagoReserva;

@Data
public class PagoReservaRequestDTO {

    @NotNull(message = "Selecciona un método de pago.")
    private MetodoPagoReserva metodoPago;

    @Pattern(regexp = "\\d{6}",
            message = "El código de aprobación debe tener exactamente 6 dígitos.")
    private String referenciaOperacion;
}
