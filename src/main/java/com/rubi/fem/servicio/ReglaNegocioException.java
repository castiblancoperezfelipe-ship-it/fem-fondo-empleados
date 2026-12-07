package com.rubi.fem.servicio;

/**
 * Error de una regla del negocio (cupo superado, asociado retirado...).
 * Se distingue de IllegalArgumentException, que usamos para "no existe" (página 404).
 */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
