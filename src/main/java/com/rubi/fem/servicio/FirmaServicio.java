package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Firma;
import com.rubi.fem.repositorio.FirmaRepositorio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Códigos de un solo uso (OTP) para firmar documentos (RN-06, RN-11).
 *
 * IMPORTANTE: estos métodos NO abren su propia transacción. Los llama FlujoFirmaServicio,
 * PrestamoServicio o ActualizacionServicio dentro de la suya. Así, cuando un código es
 * incorrecto, el intento fallido queda guardado aunque se muestre un error.
 */
@Service
public class FirmaServicio {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final FirmaRepositorio firmas;
    private final WhatsAppServicio whatsapp;
    private final int minutosVigencia;
    private final int intentosMaximos;

    public FirmaServicio(FirmaRepositorio firmas, WhatsAppServicio whatsapp,
                         @Value("${fem.otp.minutos-vigencia:10}") int minutosVigencia,
                         @Value("${fem.otp.intentos-maximos:3}") int intentosMaximos) {
        this.firmas = firmas;
        this.whatsapp = whatsapp;
        this.minutosVigencia = minutosVigencia;
        this.intentosMaximos = intentosMaximos;
    }

    public int getMinutosVigencia() { return minutosVigencia; }
    public int getIntentosMaximos() { return intentosMaximos; }

    /** RN-06: código aleatorio de 6 dígitos (000000 a 999999), con generador criptográfico. */
    static String nuevoCodigo() {
        return String.format("%06d", ALEATORIO.nextInt(1_000_000));
    }

    /**
     * Genera un código, lo guarda con su hora de envío y lo envía por WhatsApp.
     * Los códigos pendientes anteriores del mismo documento y firmante quedan vencidos
     * (solo vale el último).
     */
    public Firma generar(Firma.TipoDocumento tipo, Long referenciaId, Firma.Firmante firmante,
                         String nombre, String celular, String descripcion) {
        for (Firma anterior : firmas.findByDocTipoAndReferenciaIdAndFirmanteAndEstado(
                tipo, referenciaId, firmante, Firma.Estado.PENDIENTE)) {
            anterior.setEstado(Firma.Estado.VENCIDO);
        }
        Firma f = firmas.save(new Firma(tipo, referenciaId, firmante, nombre, celular,
                nuevoCodigo(), LocalDateTime.now()));
        whatsapp.enviar(celular, "FEM: su codigo para firmar " + descripcion + " es " + f.getCodigoOtp()
                + ". Vence en " + minutosVigencia + " minutos. No lo comparta.");
        return f;
    }

    /** Vuelve a generar y enviar un código para el mismo documento y firmante. */
    public Firma reenviar(Firma f, String descripcion) {
        if (f.isFirmada())
            throw new ReglaNegocioException("Este documento ya fue firmado por " + f.getNombreFirmante());
        return generar(f.getDocTipo(), f.getReferenciaId(), f.getFirmante(), f.getNombreFirmante(),
                f.getCelular(), descripcion);
    }

    public boolean estaVencida(Firma f) {
        return Duration.between(f.getEnviadoEl(), LocalDateTime.now()).toMinutes() >= minutosVigencia;
    }

    public LocalDateTime venceEl(Firma f) {
        return f.getEnviadoEl().plusMinutes(minutosVigencia);
    }

    /**
     * Valida el código ingresado (RN-06, RN-11). Si es correcto, la firma queda FIRMADA con
     * fecha y hora. Si no, lanza ReglaNegocioException con un mensaje claro:
     *  - código ya usado o vencido: no firma.
     *  - código incorrecto: suma un intento; al llegar al máximo se envía un código nuevo.
     */
    public void verificar(Firma f, String codigoIngresado, String descripcion) {
        if (f.isFirmada())
            throw new ReglaNegocioException("Este código ya se usó: el documento ya fue firmado");
        if (f.getEstado() == Firma.Estado.VENCIDO)
            throw new ReglaNegocioException("Este código ya no es válido. Use el último código enviado o pida uno nuevo");
        if (estaVencida(f)) {
            f.setEstado(Firma.Estado.VENCIDO);
            throw new ReglaNegocioException("El código venció (dura " + minutosVigencia
                    + " minutos). Pida un código nuevo");
        }
        String codigo = codigoIngresado == null ? "" : codigoIngresado.replaceAll("\\s", "");
        if (!codigo.matches("\\d{6}"))
            throw new ReglaNegocioException("El código tiene 6 dígitos");

        if (!iguales(codigo, f.getCodigoOtp())) {
            f.setIntentos(f.getIntentos() + 1);
            if (f.getIntentos() >= intentosMaximos) {
                f.setEstado(Firma.Estado.VENCIDO);
                Firma nueva = generar(f.getDocTipo(), f.getReferenciaId(), f.getFirmante(),
                        f.getNombreFirmante(), f.getCelular(), descripcion);
                throw new CodigoReenviadoException("Código incorrecto. Se completaron " + intentosMaximos
                        + " intentos fallidos: se envió un código nuevo al celular " + nueva.getCelularOculto(),
                        nueva.getId());
            }
            int quedan = intentosMaximos - f.getIntentos();
            throw new ReglaNegocioException("Código incorrecto. Le " + (quedan == 1 ? "queda 1 intento" : "quedan " + quedan + " intentos"));
        }

        // Código correcto y vigente: la firma queda registrada (RF-16). Ya no se puede volver a usar.
        f.setEstado(Firma.Estado.FIRMADO);
        f.setFirmadoEl(LocalDateTime.now());
    }

    public List<Firma> deDocumento(Firma.TipoDocumento tipo, Long referenciaId) {
        return firmas.findByDocTipoAndReferenciaIdOrderByEnviadoElAscIdAsc(tipo, referenciaId);
    }

    public boolean firmo(Firma.TipoDocumento tipo, Long referenciaId, Firma.Firmante firmante) {
        return firmas.existsByDocTipoAndReferenciaIdAndFirmanteAndEstado(tipo, referenciaId, firmante, Firma.Estado.FIRMADO);
    }

    /** Deja vencidos todos los códigos pendientes de un documento (cuando se cancela o rechaza). */
    public void vencerPendientes(Firma.TipoDocumento tipo, Long referenciaId) {
        firmas.findByDocTipoAndReferenciaIdAndEstado(tipo, referenciaId, Firma.Estado.PENDIENTE)
                .forEach(f -> f.setEstado(Firma.Estado.VENCIDO));
    }

    /** Compara en tiempo constante (no revela cuántos dígitos acertó). */
    private static boolean iguales(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
