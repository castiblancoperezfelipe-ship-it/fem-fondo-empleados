package com.rubi.fem.modelo;

public enum LineaCredito {
    LIBRE_INVERSION("Libre inversión"),
    EDUCACION("Educación"),
    PRODUCTOS_RUBI("Kit de productos Rubí");

    private final String etiqueta;
    LineaCredito(String etiqueta) { this.etiqueta = etiqueta; }
    public String getEtiqueta() { return etiqueta; }
}
