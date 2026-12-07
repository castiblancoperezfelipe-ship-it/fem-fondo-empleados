package com.rubi.fem.servicio;

/** RN-11: tras los intentos fallidos se generó un código nuevo; trae el id de la nueva firma. */
public class CodigoReenviadoException extends ReglaNegocioException {

    private final Long nuevaFirmaId;

    public CodigoReenviadoException(String mensaje, Long nuevaFirmaId) {
        super(mensaje);
        this.nuevaFirmaId = nuevaFirmaId;
    }

    public Long getNuevaFirmaId() { return nuevaFirmaId; }
}
