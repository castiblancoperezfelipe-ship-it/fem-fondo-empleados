package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * ENTIDAD: Firma con código OTP enviado por WhatsApp (RF-14 a RF-16, RF-18, RF-19).
 *
 * Relación POLIMÓRFICA: una firma pertenece a un préstamo o a una solicitud de
 * actualización de datos. Se identifica con doc_tipo + referencia_id (sin llave foránea,
 * porque puede apuntar a dos tablas distintas).
 *
 * Las firmas no se borran (RN-10): un código vencido o reemplazado queda con estado "vencido".
 */
@Entity
@Table(name = "firma", indexes = @Index(name = "idx_firma_documento", columnList = "doc_tipo, referencia_id"))
public class Firma {

    /** Tipo de documento firmado. Se guarda como actualizacion_datos / prestamo. */
    public enum TipoDocumento implements ConCodigo {
        ACTUALIZACION_DATOS("actualizacion_datos", "Actualización de datos"),
        PRESTAMO("prestamo", "Préstamo");

        private final String codigo, etiqueta;
        TipoDocumento(String codigo, String etiqueta) { this.codigo = codigo; this.etiqueta = etiqueta; }
        public String getCodigo() { return codigo; }
        public String getEtiqueta() { return etiqueta; }

        @Converter
        public static class Conversor extends ConversorCodigo<TipoDocumento> {
            public Conversor() { super(TipoDocumento.class); }
        }
    }

    /** Quién firma. Se guarda como empleado / gerente. */
    public enum Firmante implements ConCodigo {
        EMPLEADO("empleado", "Empleado"),
        GERENTE("gerente", "Gerente");

        private final String codigo, etiqueta;
        Firmante(String codigo, String etiqueta) { this.codigo = codigo; this.etiqueta = etiqueta; }
        public String getCodigo() { return codigo; }
        public String getEtiqueta() { return etiqueta; }

        @Converter
        public static class Conversor extends ConversorCodigo<Firmante> {
            public Conversor() { super(Firmante.class); }
        }
    }

    /** Estado de la firma. Se guarda como pendiente / firmado / vencido. */
    public enum Estado implements ConCodigo {
        PENDIENTE("pendiente", "Pendiente"),
        FIRMADO("firmado", "Firmado"),
        VENCIDO("vencido", "Vencido");

        private final String codigo, etiqueta;
        Estado(String codigo, String etiqueta) { this.codigo = codigo; this.etiqueta = etiqueta; }
        public String getCodigo() { return codigo; }
        public String getEtiqueta() { return etiqueta; }

        @Converter
        public static class Conversor extends ConversorCodigo<Estado> {
            public Conversor() { super(Estado.class); }
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_firma")
    private Long id;

    @Convert(converter = TipoDocumento.Conversor.class)
    @Column(name = "doc_tipo", nullable = false, length = 20)
    private TipoDocumento docTipo;

    /** Id del préstamo o de la solicitud de actualización. */
    @Column(name = "referencia_id", nullable = false)
    private Long referenciaId;

    @Convert(converter = Firmante.Conversor.class)
    @Column(nullable = false, length = 15)
    private Firmante firmante;

    /** Nombre de quien firma (queda en el bloque de firmas del PDF). */
    @Column(name = "nombre_firmante", nullable = false, length = 125)
    private String nombreFirmante;

    /** Celular al que se envió el código. */
    @Column(nullable = false, length = 15)
    private String celular;

    /** RN-06: código aleatorio de 6 dígitos, de un solo uso. */
    @Column(name = "codigo_otp", nullable = false, length = 6)
    private String codigoOtp;

    /** Fecha y hora de envío: con ella se calcula el vencimiento. */
    @Column(name = "enviado_el", nullable = false)
    private LocalDateTime enviadoEl;

    @Column(name = "firmado_el")
    private LocalDateTime firmadoEl;

    /** RN-11: intentos fallidos con este código. */
    @Column(nullable = false)
    private int intentos = 0;

    @Convert(converter = Estado.Conversor.class)
    @Column(nullable = false, length = 12)
    private Estado estado = Estado.PENDIENTE;

    public Firma() { }

    public Firma(TipoDocumento docTipo, Long referenciaId, Firmante firmante, String nombreFirmante,
                 String celular, String codigoOtp, LocalDateTime enviadoEl) {
        this.docTipo = docTipo;
        this.referenciaId = referenciaId;
        this.firmante = firmante;
        this.nombreFirmante = nombreFirmante;
        this.celular = celular;
        this.codigoOtp = codigoOtp;
        this.enviadoEl = enviadoEl;
    }

    public boolean isPendiente() { return estado == Estado.PENDIENTE; }
    public boolean isFirmada() { return estado == Estado.FIRMADO; }

    /** Celular con los primeros dígitos ocultos: ******4567 */
    public String getCelularOculto() {
        return celular == null || celular.length() < 4 ? "****"
                : "*".repeat(celular.length() - 4) + celular.substring(celular.length() - 4);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public TipoDocumento getDocTipo() { return docTipo; }
    public void setDocTipo(TipoDocumento docTipo) { this.docTipo = docTipo; }
    public Long getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Long referenciaId) { this.referenciaId = referenciaId; }
    public Firmante getFirmante() { return firmante; }
    public void setFirmante(Firmante firmante) { this.firmante = firmante; }
    public String getNombreFirmante() { return nombreFirmante; }
    public void setNombreFirmante(String nombreFirmante) { this.nombreFirmante = nombreFirmante; }
    public String getCelular() { return celular; }
    public void setCelular(String celular) { this.celular = celular; }
    public String getCodigoOtp() { return codigoOtp; }
    public void setCodigoOtp(String codigoOtp) { this.codigoOtp = codigoOtp; }
    public LocalDateTime getEnviadoEl() { return enviadoEl; }
    public void setEnviadoEl(LocalDateTime enviadoEl) { this.enviadoEl = enviadoEl; }
    public LocalDateTime getFirmadoEl() { return firmadoEl; }
    public void setFirmadoEl(LocalDateTime firmadoEl) { this.firmadoEl = firmadoEl; }
    public int getIntentos() { return intentos; }
    public void setIntentos(int intentos) { this.intentos = intentos; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
}
