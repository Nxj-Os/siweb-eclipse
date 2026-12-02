package pe.com.eclipsesuites.entity;

public enum EstadoAveria {

    PENDIENTE("Pendiente"),
    EN_PROCESO("En proceso"),
    RESUELTA("Resuelta");

    private final String etiqueta;

    EstadoAveria(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
