package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ENTIDAD: Afiliación al fondo (RF-05).
 * Relación 1 empleado -> 1 afiliación: la llave foránea id_empleado es UNIQUE,
 * así la base de datos impide que un empleado se afilie dos veces.
 */
@Entity
@Table(name = "afiliacion")
public class Afiliacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_afiliacion")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false, unique = true)
    private Empleado empleado;

    @Column(name = "fecha_afiliacion", nullable = false)
    private LocalDate fechaAfiliacion;

    /** Lo que el afiliado aporta cada mes (se descuenta por nómina en la sesión 5). */
    @Column(name = "aporte_mensual", nullable = false, precision = 12, scale = 2)
    private BigDecimal aporteMensual;

    /** Suma de todos sus aportes. Lo actualiza AfiliacionServicio al registrar cada aporte (RF-06). */
    @Column(name = "saldo_ahorro", nullable = false, precision = 14, scale = 2)
    private BigDecimal saldoAhorro = BigDecimal.ZERO;

    public Afiliacion() { }

    public Afiliacion(Empleado empleado, LocalDate fechaAfiliacion, BigDecimal aporteMensual) {
        this.empleado = empleado;
        this.fechaAfiliacion = fechaAfiliacion;
        this.aporteMensual = aporteMensual;
    }

    /** Suma un aporte al saldo de ahorro. */
    public void abonar(BigDecimal valor) {
        saldoAhorro = saldoAhorro.add(valor);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Empleado getEmpleado() { return empleado; }
    public void setEmpleado(Empleado empleado) { this.empleado = empleado; }
    public LocalDate getFechaAfiliacion() { return fechaAfiliacion; }
    public void setFechaAfiliacion(LocalDate fechaAfiliacion) { this.fechaAfiliacion = fechaAfiliacion; }
    public BigDecimal getAporteMensual() { return aporteMensual; }
    public void setAporteMensual(BigDecimal aporteMensual) { this.aporteMensual = aporteMensual; }
    public BigDecimal getSaldoAhorro() { return saldoAhorro; }
    public void setSaldoAhorro(BigDecimal saldoAhorro) { this.saldoAhorro = saldoAhorro; }
}
