package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * ENTIDAD: Crédito que el fondo presta al empleado.
 * N créditos -> 1 empleado  (@ManyToOne)
 * 1 crédito  -> N cuotas    (@OneToMany con cascade: al guardar el crédito se guardan sus cuotas)
 */
@Entity
@Table(name = "creditos")
public class Credito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    /** Tasa de interés mensual en porcentaje, ej: 1.2 = 1.2% mensual */
    @Column(name = "tasa_mensual", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaMensual;

    @Column(name = "plazo_meses", nullable = false)
    private Integer plazoMeses;

    /** N préstamos -> 1 tipo de préstamo (Vehículo, Libre, Educativo, Libranza). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo", nullable = false)
    private TipoPrestamo tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCredito estado = EstadoCredito.SOLICITADO;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDate fechaSolicitud = LocalDate.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado")
    private Empleado empleado;

    @OneToMany(mappedBy = "credito", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero ASC")
    private List<Cuota> cuotas = new ArrayList<>();

    public void agregarCuota(Cuota cuota) {
        cuota.setCredito(this);
        cuotas.add(cuota);
    }

    public BigDecimal getSaldoPendiente() {
        return cuotas.stream().filter(c -> !c.isPagada())
                .map(Cuota::getCapital).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public long getCuotasPagadas() {
        return cuotas.stream().filter(Cuota::isPagada).count();
    }

    /** Porcentaje de cuotas pagadas (0 a 100), para la barra de progreso. */
    public int getPorcentajePagado() {
        return cuotas.isEmpty() ? 0 : (int) Math.round(getCuotasPagadas() * 100.0 / cuotas.size());
    }

    /** Cuota fija mensual (la primera de la tabla). */
    public BigDecimal getValorCuotaFija() {
        return cuotas.isEmpty() ? BigDecimal.ZERO : cuotas.get(0).getValorCuota();
    }

    /** Total de intereses que paga el empleado en todo el crédito. */
    public BigDecimal getTotalIntereses() {
        return cuotas.stream().map(Cuota::getInteres).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La siguiente cuota que se puede pagar (las cuotas se pagan en orden). */
    public Cuota getProximaCuota() {
        return cuotas.stream().filter(c -> !c.isPagada()).findFirst().orElse(null);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public BigDecimal getTasaMensual() { return tasaMensual; }
    public void setTasaMensual(BigDecimal tasaMensual) { this.tasaMensual = tasaMensual; }
    public Integer getPlazoMeses() { return plazoMeses; }
    public void setPlazoMeses(Integer plazoMeses) { this.plazoMeses = plazoMeses; }
    public TipoPrestamo getTipo() { return tipo; }
    public void setTipo(TipoPrestamo tipo) { this.tipo = tipo; }
    public EstadoCredito getEstado() { return estado; }
    public void setEstado(EstadoCredito estado) { this.estado = estado; }
    public LocalDate getFechaSolicitud() { return fechaSolicitud; }
    public void setFechaSolicitud(LocalDate fechaSolicitud) { this.fechaSolicitud = fechaSolicitud; }
    public Empleado getEmpleado() { return empleado; }
    public void setEmpleado(Empleado empleado) { this.empleado = empleado; }
    public List<Cuota> getCuotas() { return cuotas; }
    public void setCuotas(List<Cuota> cuotas) { this.cuotas = cuotas; }
}
