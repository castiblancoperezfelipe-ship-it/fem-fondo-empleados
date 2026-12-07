package com.rubi.fem.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * ENTIDAD: Asociado (empleada/o de Rubí Cosméticos afiliada al fondo).
 * Hibernate convierte esta clase en la tabla "asociados".
 */
@Entity
@Table(name = "asociados")
public class Asociado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // llave primaria autoincremental
    private Long id;

    @NotBlank(message = "La cédula es obligatoria")
    @Pattern(regexp = "[0-9]{5,15}", message = "La cédula debe tener solo números (5 a 15 dígitos)")
    @Column(nullable = false, unique = true, length = 15)
    private String cedula;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(nullable = false, length = 60)
    private String nombres;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(nullable = false, length = 60)
    private String apellidos;

    @NotBlank(message = "El cargo es obligatorio")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(length = 60)
    private String cargo;          // Asesora de belleza, Maquilladora, Cajera...

    @NotBlank(message = "La tienda es obligatoria")
    @Size(max = 60, message = "Máximo 60 caracteres")
    @Column(length = 60)
    private String tienda;         // Tienda / sede donde trabaja

    @Email(message = "Correo no válido")
    @Size(max = 100, message = "Máximo 100 caracteres")
    @Column(length = 100)
    private String correo;

    @NotNull(message = "El salario es obligatorio")
    @Positive(message = "El salario debe ser mayor a 0")
    @Digits(integer = 10, fraction = 2, message = "Salario no válido")
    @Column(precision = 12, scale = 2)
    private BigDecimal salario;

    @NotNull(message = "La fecha de ingreso es obligatoria")
    @PastOrPresent(message = "La fecha de ingreso no puede ser futura")
    @Column(name = "fecha_ingreso")
    private LocalDate fechaIngreso = LocalDate.now();

    private boolean activo = true;

    /* ---------- RELACIONES (1 asociado -> N aportes / N créditos) ---------- */

    @OneToMany(mappedBy = "asociado", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha DESC")
    private List<Aporte> aportes = new ArrayList<>();

    @OneToMany(mappedBy = "asociado", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fechaSolicitud DESC")
    private List<Credito> creditos = new ArrayList<>();

    public Asociado() { }

    public Asociado(String cedula, String nombres, String apellidos, String cargo,
                    String tienda, String correo, BigDecimal salario, LocalDate fechaIngreso) {
        this.cedula = cedula;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.cargo = cargo;
        this.tienda = tienda;
        this.correo = correo;
        this.salario = salario;
        this.fechaIngreso = fechaIngreso;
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
    public String getCedula() { return cedula; }
    public void setCedula(String cedula) { this.cedula = cedula; }
    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }
    public String getTienda() { return tienda; }
    public void setTienda(String tienda) { this.tienda = tienda; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public BigDecimal getSalario() { return salario; }
    public void setSalario(BigDecimal salario) { this.salario = salario; }
    public LocalDate getFechaIngreso() { return fechaIngreso; }
    public void setFechaIngreso(LocalDate fechaIngreso) { this.fechaIngreso = fechaIngreso; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public List<Aporte> getAportes() { return aportes; }
    public void setAportes(List<Aporte> aportes) { this.aportes = aportes; }
    public List<Credito> getCreditos() { return creditos; }
    public void setCreditos(List<Credito> creditos) { this.creditos = creditos; }
}
