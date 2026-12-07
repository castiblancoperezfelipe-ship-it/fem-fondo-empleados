package com.rubi.fem.modelo;

public enum TipoAporte {
    AHORRO_OBLIGATORIO("Ahorro obligatorio"),
    AHORRO_VOLUNTARIO("Ahorro voluntario");

    private final String etiqueta;
    TipoAporte(String etiqueta) { this.etiqueta = etiqueta; }
    public String getEtiqueta() { return etiqueta; }
}
