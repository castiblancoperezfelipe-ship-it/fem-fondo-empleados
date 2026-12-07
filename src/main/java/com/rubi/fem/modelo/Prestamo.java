package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * ENTIDAD: Préstamo que el fondo otorga a un empleado afiliado (tabla "prestamo" del taller).
 * N préstamos -> 1 empleado        (@ManyToOne)
 * N préstamos -> 1 tipo de préstamo (@ManyToOne)
 * 1 préstamo  -> N cuotas del plan de pagos (@OneToMany con cascade: al guardar
 *                el préstamo se guarda su plan de pagos). Los préstamos nunca se borran (RN-10).
 */
@Entity
@Table(name = "prestamo")
public class Prestamo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_prestamo")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Empleado empleado;

    /** N préstamos -> 1 tipo de préstamo (Vehículo, Libre, Educativo, Libranza). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo", nullable = false)
    private TipoPrestamo tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "plazo_meses", nullable = false)
    private Integer plazoMeses;

    /** Tasa mensual aplicada (en %, ej: 1.2 = 1,2%). Se copia del tipo al solicitar. */
    @Column(name = "tasa", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaMensual;

    /** Cuota fija calculada con amortización francesa (RN-03). */
    @Column(name = "cuota_mensual", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuotaMensual;

    /** RF-12: si la cuota se descuenta por nómina (libranza). */
    @Column(name = "descuenta_nomina", nullable = false)
    private boolean descuentaNomina = true;

    /** Se guarda como texto: solicitado / aprobado / en_pago / pagado / rechazado. */
    @Convert(converter = EstadoPrestamo.Conversor.class)
    @Column(nullable = false, length = 15)
    private EstadoPrestamo estado = EstadoPrestamo.SOLICITADO;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDate fechaSolicitud = LocalDate.now();

    @OneToMany(mappedBy = "prestamo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero ASC")
    private List<Cuota> cuotas = new ArrayList<>();

    public void agregarCuota(Cuota cuota) {
        cuota.setPrestamo(this);
        cuotas.add(cuota);
    }

    /** Aprobado o en pago: el préstamo está vivo y se le cobra la cuota. */
    public boolean isVigente() {
        return estado == EstadoPrestamo.APROBADO || estado == EstadoPrestamo.EN_PAGO;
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

    /** Cuota fija mensual (alias usado en las vistas). */
    public BigDecimal getValorCuotaFija() {
        return cuotaMensual != null ? cuotaMensual : BigDecimal.ZERO;
    }

    /** Total de intereses que paga el empleado en todo el préstamo. */
    public BigDecimal getTotalIntereses() {
        return cuotas.stream().map(Cuota::getInteres).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La siguiente cuota que se puede pagar (las cuotas se pagan en orden). */
    public Cuota getProximaCuota() {
        return cuotas.stream().filter(c -> !c.isPagada()).findFirst().orElse(null);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Empleado getEmpleado() { return empleado; }
    public void setEmpleado(Empleado empleado) { this.empleado = empleado; }
    public TipoPrestamo getTipo() { return tipo; }
    public void setTipo(TipoPrestamo tipo) { this.tipo = tipo; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public Integer getPlazoMeses() { return plazoMeses; }
    public void setPlazoMeses(Integer plazoMeses) { this.plazoMeses = plazoMeses; }
    public BigDecimal getTasaMensual() { return tasaMensual; }
    public void setTasaMensual(BigDecimal tasaMensual) { this.tasaMensual = tasaMensual; }
    public BigDecimal getCuotaMensual() { return cuotaMensual; }
    public void setCuotaMensual(BigDecimal cuotaMensual) { this.cuotaMensual = cuotaMensual; }
    public boolean isDescuentaNomina() { return descuentaNomina; }
    public void setDescuentaNomina(boolean descuentaNomina) { this.descuentaNomina = descuentaNomina; }
    public EstadoPrestamo getEstado() { return estado; }
    public void setEstado(EstadoPrestamo estado) { this.estado = estado; }
    public LocalDate getFechaSolicitud() { return fechaSolicitud; }
    public void setFechaSolicitud(LocalDate fechaSolicitud) { this.fechaSolicitud = fechaSolicitud; }
    public List<Cuota> getCuotas() { return cuotas; }
    public void setCuotas(List<Cuota> cuotas) { this.cuotas = cuotas; }
}
