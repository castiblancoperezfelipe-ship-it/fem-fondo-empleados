package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Firma;
import com.rubi.fem.modelo.Prestamo;
import com.rubi.fem.modelo.SolicitudActualizacion;
import com.rubi.fem.repositorio.FirmaRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Orquesta la firma de un documento con el código recibido por WhatsApp (RF-15, RF-16, RF-19, RN-08).
 *
 * Transacción: noRollbackFor = ReglaNegocioException. Si el código está mal, se muestra el error
 * pero el intento fallido SÍ queda guardado (si no, se podría probar códigos sin límite).
 * Por eso las validaciones del documento se hacen ANTES de revisar el código, y lo que va
 * después del código ya no puede fallar por reglas de negocio.
 */
@Service
public class FlujoFirmaServicio {

    /** Lo que se muestra en la pantalla de firma. */
    public record Vista(Firma firma, String titulo, String detalle, String volverA, String documentoUrl,
                        LocalDateTime venceEl, boolean vencida, int intentosRestantes) { }

    /** Resultado de una firma correcta: mensaje y a dónde volver. */
    public record Resultado(String mensaje, String volverA) { }

    private final FirmaRepositorio firmas;
    private final FirmaServicio firmaServicio;
    private final ActualizacionServicio actualizaciones;
    private final PrestamoServicio prestamos;

    public FlujoFirmaServicio(FirmaRepositorio firmas, FirmaServicio firmaServicio,
                              ActualizacionServicio actualizaciones, PrestamoServicio prestamos) {
        this.firmas = firmas;
        this.firmaServicio = firmaServicio;
        this.actualizaciones = actualizaciones;
        this.prestamos = prestamos;
    }

    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public Resultado firmar(Long firmaId, String codigo) {
        Firma f = buscar(firmaId);
        return switch (f.getDocTipo()) {
            case ACTUALIZACION_DATOS -> {
                SolicitudActualizacion s = actualizaciones.validarAplicable(f.getReferenciaId());
                firmaServicio.verificar(f, codigo, ActualizacionServicio.descripcion(s.getId()));
                actualizaciones.aplicar(s);                                           // RN-07
                yield new Resultado("Firma registrada. Los datos de " + s.getEmpleado().getNombreCompleto()
                        + " quedaron actualizados.", "/empleados/" + s.getEmpleado().getId());
            }
            case PRESTAMO -> {
                String desc = PrestamoServicio.descripcion(f.getReferenciaId());
                if (f.getFirmante() == Firma.Firmante.EMPLEADO) {
                    Prestamo p = prestamos.validarFirmaEmpleado(f.getReferenciaId());
                    prestamos.gerentePara(p);
                    firmaServicio.verificar(f, codigo, desc);
                    Firma g = prestamos.enviarCodigoGerente(p);                       // RF-19
                    yield new Resultado("Firma del empleado registrada. Se envió el código al gerente "
                            + g.getNombreFirmante() + " (celular " + g.getCelularOculto() + ").",
                            "/prestamos/" + p.getId());
                }
                Prestamo p = prestamos.validarFirmaGerente(f.getReferenciaId());
                firmaServicio.verificar(f, codigo, desc);
                prestamos.aprobarConFirmas(p);                                        // RN-08
                yield new Resultado("Firma del gerente registrada. El préstamo #" + p.getId()
                        + " quedó APROBADO con las dos firmas.", "/prestamos/" + p.getId());
            }
        };
    }

    /** Pide un código nuevo para la misma firma (el anterior queda vencido). */
    @Transactional
    public Firma reenviar(Long firmaId) {
        Firma f = buscar(firmaId);
        if (f.isFirmada())
            throw new ReglaNegocioException("Este documento ya fue firmado por " + f.getNombreFirmante());
        String desc = switch (f.getDocTipo()) {
            case ACTUALIZACION_DATOS -> ActualizacionServicio.descripcion(
                    actualizaciones.validarAplicable(f.getReferenciaId()).getId());
            case PRESTAMO -> {
                if (f.getFirmante() == Firma.Firmante.EMPLEADO) prestamos.validarFirmaEmpleado(f.getReferenciaId());
                else prestamos.validarFirmaGerente(f.getReferenciaId());
                yield PrestamoServicio.descripcion(f.getReferenciaId());
            }
        };
        return firmaServicio.reenviar(f, desc);
    }

    @Transactional(readOnly = true)
    public Vista vista(Long firmaId) {
        Firma f = buscar(firmaId);
        String titulo, detalle, volverA, documentoUrl = null;
        if (f.getDocTipo() == Firma.TipoDocumento.ACTUALIZACION_DATOS) {
            SolicitudActualizacion s = actualizaciones.buscar(f.getReferenciaId());
            titulo = "Actualización de datos #" + s.getId() + " de " + s.getEmpleado().getNombreCompleto();
            detalle = s.getResumenCambios();
            volverA = "/empleados/" + s.getEmpleado().getId();
        } else {
            Prestamo p = prestamos.buscar(f.getReferenciaId());
            titulo = "Préstamo #" + p.getId() + " de " + p.getEmpleado().getNombreCompleto();
            detalle = p.getTipo().getNombre() + ": $" + PrestamoServicio.pesos(p.getMonto()) + " a "
                    + p.getPlazoMeses() + " meses, cuota fija de $" + PrestamoServicio.pesos(p.getCuotaMensual());
            volverA = "/prestamos/" + p.getId();
            documentoUrl = "/prestamos/" + p.getId() + "/documento";
        }
        boolean vencida = f.getEstado() == Firma.Estado.VENCIDO || (f.isPendiente() && firmaServicio.estaVencida(f));
        int restantes = Math.max(0, firmaServicio.getIntentosMaximos() - f.getIntentos());
        return new Vista(f, titulo, detalle, volverA, documentoUrl, firmaServicio.venceEl(f), vencida, restantes);
    }

    private Firma buscar(Long id) {
        return firmas.findById(id).orElseThrow(() -> new IllegalArgumentException("La firma #" + id + " no existe"));
    }
}
