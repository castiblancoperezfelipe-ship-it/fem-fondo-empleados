package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ENTIDAD: Descuento por nómina de un período (RF-21).
 * Por cada empleado y período hay un descuento del aporte al fondo y uno por cada cuota
 * de préstamo aprobado. El del aporte no apunta a ningún préstamo (prestamo_id es opcional).
 * Los descuentos no se borran (RN-10): son el historial de lo recaudado.
 */
@Entity
@Table(name = "descuento_nomina",
       indexes = @Index(name = "idx_descuento_periodo", columnList = "periodo"),
       uniqueConstraints = @UniqueConstraint(name = "uk_descuento",
               columnNames = {"periodo", "id_empleado", "concepto", "prestamo_id"}))
public class DescuentoNomina {

    public enum Concepto implements ConCodigo {
        APORTE("aporte", "Aporte al fondo"),
        CUOTA("cuota", "Cuota de préstamo");

        private final String codigo, etiqueta;
        Concepto(String codigo, String etiqueta) { this.codigo = codigo; this.etiqueta = etiqueta; }
        public String getCodigo() { return codigo; }
        public String getEtiqueta() { return etiqueta; }

        @Converter
        public static class Conversor extends ConversorCodigo<Concepto> {
            public Conversor() { super(Concepto.class); }
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_descuento")
    private Long id;

    /** Período en formato AAAA-MM, ej: 2026-12. */
    @Column(nullable = false, length = 7)
    private String periodo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Empleado empleado;

    /** Opcional: solo los descuentos de cuota apuntan a su préstamo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prestamo_id")
    private Prestamo prestamo;

    /** Número de la cuota del plan de pagos que se pagó con este descuento. */
    @Column(name = "numero_cuota")
    private Integer numeroCuota;

    @Convert(converter = Concepto.Conversor.class)
    @Column(nullable = false, length = 10)
    private Concepto concepto;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "generado_el", nullable = false)
    private LocalDateTime generadoEl;

    public DescuentoNomina() { }

    public DescuentoNomina(String periodo, Empleado empleado, Prestamo prestamo, Integer numeroCuota,
                           Concepto concepto, BigDecimal valor, LocalDateTime generadoEl) {
        this.periodo = periodo;
        this.empleado = empleado;
        this.prestamo = prestamo;
        this.numeroCuota = numeroCuota;
        this.concepto = concepto;
        this.valor = valor;
        this.generadoEl = generadoEl;
    }

    public Long getId() { return id; }
    public String getPeriodo() { return periodo; }
    public Empleado getEmpleado() { return empleado; }
    public Prestamo getPrestamo() { return prestamo; }
    public Integer getNumeroCuota() { return numeroCuota; }
    public Concepto getConcepto() { return concepto; }
    public BigDecimal getValor() { return valor; }
    public LocalDateTime getGeneradoEl() { return generadoEl; }
}
