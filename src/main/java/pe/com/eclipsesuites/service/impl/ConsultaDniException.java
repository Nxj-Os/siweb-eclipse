package pe.com.eclipsesuites.service.impl;

import org.springframework.http.HttpStatus;

public class ConsultaDniException extends RuntimeException {

    private final HttpStatus estado;

    public ConsultaDniException(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public HttpStatus getEstado() {
        return estado;
    }
}
