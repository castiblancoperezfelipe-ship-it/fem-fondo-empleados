package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ENTIDAD: Aporte (ahorro mensual que hace el asociado al fondo).
 * Relación N aportes -> 1 asociado  (@ManyToOne).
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
    @JoinColumn(name = "asociado_id")     // llave foránea en la tabla aportes
    private Asociado asociado;

    public Aporte() { }

    public Aporte(Asociado asociado, BigDecimal valor, LocalDate fecha, TipoAporte tipo) {
        this.asociado = asociado;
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
    public Asociado getAsociado() { return asociado; }
    public void setAsociado(Asociado asociado) { this.asociado = asociado; }
}
