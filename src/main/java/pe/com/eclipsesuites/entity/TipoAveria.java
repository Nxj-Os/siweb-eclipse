package pe.com.eclipsesuites.entity;

public enum TipoAveria {

    ELECTRICIDAD("Electricidad"),
    AGUA("Agua"),
    MOBILIARIO("Mobiliario"),
    OTRO("Otro");

    private final String etiqueta;

    TipoAveria(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
