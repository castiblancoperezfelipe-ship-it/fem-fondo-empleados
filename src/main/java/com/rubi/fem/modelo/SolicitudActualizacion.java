package com.rubi.fem.modelo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ENTIDAD: Solicitud de cambio de los datos de un empleado (RF-13).
 * Guarda los datos NUEVOS; el empleado no cambia hasta que firma con su código (RN-07).
 * 1 solicitud -> N firmas (relación polimórfica doc_tipo = actualizacion_datos).
 * Las solicitudes no se borran: son la evidencia de que el empleado autorizó el cambio.
 */
@Entity
@Table(name = "actualizacion_datos")
public class SolicitudActualizacion {

    public enum Estado implements ConCodigo {
        PENDIENTE_FIRMA("pendiente_firma", "Pendiente de firma"),
        APLICADA("aplicada", "Aplicada"),
        CANCELADA("cancelada", "Cancelada");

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
    @Column(name = "id_actualizacion")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Empleado empleado;

    // ---- datos nuevos ----
    @Column(nullable = false, length = 15)  private String documento;
    @Column(nullable = false, length = 60)  private String nombres;
    @Column(nullable = false, length = 60)  private String apellidos;
    @Column(nullable = false, length = 15)  private String celular;
    @Column(length = 80)                    private String correo;
    @Column(length = 120)                   private String direccion;
    @Column(name = "fecha_nacimiento", nullable = false) private LocalDate fechaNacimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cargo_id", nullable = false)
    private Cargo cargo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal salario;

    /** Texto con lo que cambia, ej: "Celular: 310... → 320...". Queda como evidencia. */
    @Column(name = "resumen_cambios", nullable = false, length = 1000)
    private String resumenCambios;

    @Convert(converter = Estado.Conversor.class)
    @Column(nullable = false, length = 20)
    private Estado estado = Estado.PENDIENTE_FIRMA;

    @Column(name = "creada_el", nullable = false)
    private LocalDateTime creadaEl;

    @Column(name = "aplicada_el")
    private LocalDateTime aplicadaEl;

    public boolean isPendiente() { return estado == Estado.PENDIENTE_FIRMA; }

    /** Copia los datos nuevos al empleado (solo se llama cuando ya firmó). */
    public void aplicarA(Empleado e) {
        e.setDocumento(documento);
        e.setNombres(nombres);
        e.setApellidos(apellidos);
        e.setCelular(celular);
        e.setCorreo(correo);
        e.setDireccion(direccion);
        e.setFechaNacimiento(fechaNacimiento);
        e.setCargo(cargo);
        e.setSalario(salario);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Empleado getEmpleado() { return empleado; }
    public void setEmpleado(Empleado empleado) { this.empleado = empleado; }
    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = documento; }
    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public String getCelular() { return celular; }
    public void setCelular(String celular) { this.celular = celular; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(LocalDate fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }
    public Cargo getCargo() { return cargo; }
    public void setCargo(Cargo cargo) { this.cargo = cargo; }
    public BigDecimal getSalario() { return salario; }
    public void setSalario(BigDecimal salario) { this.salario = salario; }
    public String getResumenCambios() { return resumenCambios; }
    public void setResumenCambios(String resumenCambios) { this.resumenCambios = resumenCambios; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public LocalDateTime getCreadaEl() { return creadaEl; }
    public void setCreadaEl(LocalDateTime creadaEl) { this.creadaEl = creadaEl; }
    public LocalDateTime getAplicadaEl() { return aplicadaEl; }
    public void setAplicadaEl(LocalDateTime aplicadaEl) { this.aplicadaEl = aplicadaEl; }
}
