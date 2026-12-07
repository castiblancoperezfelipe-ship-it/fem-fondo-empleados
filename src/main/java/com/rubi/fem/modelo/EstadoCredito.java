package com.rubi.fem.modelo;

public enum EstadoCredito {
    SOLICITADO("Solicitado"),
    APROBADO("Aprobado"),
    RECHAZADO("Rechazado"),
    PAGADO("Pagado");

    private final String etiqueta;
    EstadoCredito(String etiqueta) { this.etiqueta = etiqueta; }
    public String getEtiqueta() { return etiqueta; }
}
