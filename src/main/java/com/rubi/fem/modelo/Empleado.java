package com.rubi.fem.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * ENTIDAD: Empleado (RF-01, RF-02).
 * Hibernate convierte esta clase en la tabla "empleado".
 * N empleados -> 1 cargo (@ManyToOne).
 */
@Entity
@Table(name = "empleado")
public class Empleado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // llave primaria autoincremental
    @Column(name = "id_empleado")
    private Long id;

    @NotBlank(message = "El documento es obligatorio")
    @Pattern(regexp = "[0-9]{5,15}", message = "El documento debe tener solo números (5 a 15 dígitos)")
    @Column(nullable = false, unique = true, length = 15)     // RN-01: documento único
    private String documento;

    @NotBlank(message = "Los nombres son obligatorios")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(nullable = false, length = 60)
    private String nombres;

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(nullable = false, length = 60)
    private String apellidos;

    /** Número de WhatsApp donde llegan los códigos de firma. */
    @NotBlank(message = "El celular es obligatorio")
    @Pattern(regexp = "3[0-9]{9}", message = "El celular debe tener 10 dígitos y empezar por 3 (ej: 3101234567)")
    @Column(nullable = false, unique = true, length = 15)     // RN-01: celular único
    private String celular;

    @Email(message = "Correo no válido")
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(length = 80)
    private String correo;

    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(length = 120)
    private String direccion;

    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    @Column(name = "fecha_nacimiento", nullable = false)
    private LocalDate fechaNacimiento;

    @NotNull(message = "Selecciona el cargo")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cargo_id", nullable = false)
    private Cargo cargo;

    @NotNull(message = "El salario es obligatorio")
    @Positive(message = "El salario debe ser mayor a 0")
    @Digits(integer = 10, fraction = 2, message = "Salario no válido")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal salario;

    /** Borrado lógico (RF-04): un empleado nunca se borra de la base, solo se inactiva. */
    @Column(nullable = false)
    private boolean activo = true;

    /* ---------- RELACIONES (1 empleado -> N aportes / N préstamos) ----------
     * Sin cascade ni orphanRemoval: el historial del fondo no se borra (RN-10).
     * Los aportes y préstamos se guardan con su propio repositorio. */

    @OneToMany(mappedBy = "empleado")
    @OrderBy("fecha DESC")
    private List<Aporte> aportes = new ArrayList<>();

    @OneToMany(mappedBy = "empleado")
    @OrderBy("fechaSolicitud DESC")
    private List<Prestamo> prestamos = new ArrayList<>();

    /** 1 empleado -> 1 afiliación (null si no se ha afiliado al fondo). */
    @OneToOne(mappedBy = "empleado")
    private Afiliacion afiliacion;

    public boolean isAfiliado() { return afiliacion != null; }

    public Empleado() { }

    public Empleado(String documento, String nombres, String apellidos, String celular, String correo,
                    String direccion, LocalDate fechaNacimiento, Cargo cargo, BigDecimal salario) {
        this.documento = documento;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.celular = celular;
        this.correo = correo;
        this.direccion = direccion;
        this.fechaNacimiento = fechaNacimiento;
        this.cargo = cargo;
        this.salario = salario;
    }

    public String getNombreCompleto() { return nombres + " " + apellidos; }

    public String getIniciales() {
        String n = (nombres == null || nombres.isBlank()) ? "" : nombres.strip().substring(0, 1);
        String a = (apellidos == null || apellidos.isBlank()) ? "" : apellidos.strip().substring(0, 1);
        return (n + a).toUpperCase();
    }

    // ---------- getters y setters ----------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public List<Aporte> getAportes() { return aportes; }
    public void setAportes(List<Aporte> aportes) { this.aportes = aportes; }
    public List<Prestamo> getPrestamos() { return prestamos; }
    public void setPrestamos(List<Prestamo> prestamos) { this.prestamos = prestamos; }
    public Afiliacion getAfiliacion() { return afiliacion; }
    public void setAfiliacion(Afiliacion afiliacion) { this.afiliacion = afiliacion; }
}
