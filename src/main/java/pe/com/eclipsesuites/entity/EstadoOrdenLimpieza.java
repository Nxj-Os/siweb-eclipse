package pe.com.eclipsesuites.entity;

/**
 * Ciclo de vida de una orden de limpieza creada al hacer check-out:
 * {@code PENDIENTE} → {@code EN_CURSO} → {@code FINALIZADA}.
 */
public enum EstadoOrdenLimpieza {
    PENDIENTE("Pendiente"),
    EN_CURSO("En curso"),
    FINALIZADA("Finalizada");

    private final String etiqueta;

    EstadoOrdenLimpieza(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
