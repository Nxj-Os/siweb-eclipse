package pe.com.eclipsesuites.dto.response;

import pe.com.eclipsesuites.entity.ExtensionEstadia;

public class ExtensionPendienteRecepcionDTO {

    private final ExtensionEstadia extension;
    private final String detallePago;

    public ExtensionPendienteRecepcionDTO(ExtensionEstadia extension, String detallePago) {
        this.extension = extension;
        this.detallePago = detallePago;
    }

    public ExtensionEstadia getExtension() {
        return extension;
    }

    public String getDetallePago() {
        return detallePago;
    }
}
