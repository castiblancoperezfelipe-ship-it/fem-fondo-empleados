package com.rubi.fem.modelo;

import jakarta.persistence.AttributeConverter;

/**
 * Convierte un enum a su código de texto para la base de datos y al revés.
 * Así las columnas guardan los valores que pide el taller (pendiente, firmado, ...).
 */
public abstract class ConversorCodigo<E extends Enum<E> & ConCodigo> implements AttributeConverter<E, String> {

    private final Class<E> tipo;

    protected ConversorCodigo(Class<E> tipo) {
        this.tipo = tipo;
    }

    @Override
    public String convertToDatabaseColumn(E valor) {
        return valor == null ? null : valor.getCodigo();
    }

    @Override
    public E convertToEntityAttribute(String codigo) {
        if (codigo == null) return null;
        for (E e : tipo.getEnumConstants()) if (e.getCodigo().equals(codigo)) return e;
        throw new IllegalArgumentException("Código desconocido para " + tipo.getSimpleName() + ": " + codigo);
    }
}
