package com.rubi.fem.servicio;

/**
 * Error de una regla del negocio (documento repetido, empleado inactivo, cupo superado...).
 * Se distingue de IllegalArgumentException, que usamos para "no existe" (página 404).
 * Si el error es de un campo del formulario, "campo" dice cuál para marcarlo en rojo.
 */
public class ReglaNegocioException extends RuntimeException {

    private final String campo;

    public ReglaNegocioException(String mensaje) {
        this(null, mensaje);
    }

    public ReglaNegocioException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() { return campo; }
}
