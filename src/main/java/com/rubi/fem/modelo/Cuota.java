package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ENTIDAD: Cuota mensual de un crédito (tabla de amortización).
 * N cuotas -> 1 crédito (@ManyToOne)
 */
@Entity
@Table(name = "cuotas")
public class Cuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer numero;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    @Column(name = "valor_cuota", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorCuota;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal capital;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal interes;

    @Column(name = "saldo_despues", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoDespues;

    private boolean pagada = false;

    @Column(name = "fecha_pago")
    private LocalDate fechaPago;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credito_id")
    private Credito credito;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public void setFechaVencimiento(LocalDate fechaVencimiento) { this.fechaVencimiento = fechaVencimiento; }
    public BigDecimal getValorCuota() { return valorCuota; }
    public void setValorCuota(BigDecimal valorCuota) { this.valorCuota = valorCuota; }
    public BigDecimal getCapital() { return capital; }
    public void setCapital(BigDecimal capital) { this.capital = capital; }
    public BigDecimal getInteres() { return interes; }
    public void setInteres(BigDecimal interes) { this.interes = interes; }
    public BigDecimal getSaldoDespues() { return saldoDespues; }
    public void setSaldoDespues(BigDecimal saldoDespues) { this.saldoDespues = saldoDespues; }
    public boolean isPagada() { return pagada; }
    public void setPagada(boolean pagada) { this.pagada = pagada; }
    public LocalDate getFechaPago() { return fechaPago; }
    public void setFechaPago(LocalDate fechaPago) { this.fechaPago = fechaPago; }
    public Credito getCredito() { return credito; }
    public void setCredito(Credito credito) { this.credito = credito; }
}
