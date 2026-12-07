package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ENTIDAD: Aporte (ahorro mensual que hace el empleado al fondo).
 * Relación N aportes -> 1 empleado  (@ManyToOne).
 */
@Entity
@Table(name = "aportes")
public class Aporte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate fecha = LocalDate.now();

    @Enumerated(EnumType.STRING)          // guarda el texto del enum, no el número
    @Column(nullable = false, length = 30)
    private TipoAporte tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado")     // llave foránea en la tabla aportes
    private Empleado empleado;

    public Aporte() { }

    public Aporte(Empleado empleado, BigDecimal valor, LocalDate fecha, TipoAporte tipo) {
        this.empleado = empleado;
        this.valor = valor;
        this.fecha = fecha;
        this.tipo = tipo;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public TipoAporte getTipo() { return tipo; }
    public void setTipo(TipoAporte tipo) { this.tipo = tipo; }
    public Empleado getEmpleado() { return empleado; }
    public void setEmpleado(Empleado empleado) { this.empleado = empleado; }
}
