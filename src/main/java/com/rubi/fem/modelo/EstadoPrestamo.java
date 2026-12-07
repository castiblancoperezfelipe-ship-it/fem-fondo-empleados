package com.rubi.fem.modelo;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Estados del préstamo. En la base se guardan con los códigos del taller
 * (solicitado / aprobado / en_pago / pagado) más "rechazado".
 */
public enum EstadoPrestamo {
    SOLICITADO("solicitado", "Solicitado"),
    APROBADO("aprobado", "Aprobado"),
    EN_PAGO("en_pago", "En pago"),
    PAGADO("pagado", "Pagado"),
    RECHAZADO("rechazado", "Rechazado");

    private final String codigo;
    private final String etiqueta;

    EstadoPrestamo(String codigo, String etiqueta) {
        this.codigo = codigo;
        this.etiqueta = etiqueta;
    }

    public String getCodigo() { return codigo; }
    public String getEtiqueta() { return etiqueta; }

    public static EstadoPrestamo desdeCodigo(String codigo) {
        for (EstadoPrestamo e : values()) if (e.codigo.equals(codigo)) return e;
        throw new IllegalArgumentException("Estado de préstamo desconocido: " + codigo);
    }

    /** Convierte el enum al texto de la columna estado y al revés. */
    @Converter
    public static class Conversor implements AttributeConverter<EstadoPrestamo, String> {
        @Override
        public String convertToDatabaseColumn(EstadoPrestamo estado) {
            return estado == null ? null : estado.codigo;
        }

        @Override
        public EstadoPrestamo convertToEntityAttribute(String codigo) {
            return codigo == null ? null : desdeCodigo(codigo);
        }
    }
}
