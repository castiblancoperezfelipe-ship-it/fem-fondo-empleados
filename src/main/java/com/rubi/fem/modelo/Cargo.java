package com.rubi.fem.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/**
 * ENTIDAD: Cargo (RF-02).
 * Relación 1 cargo -> N empleados: la llave foránea (cargo_id) está en la tabla empleado.
 */
@Entity
@Table(name = "cargo")
public class Cargo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cargo")
    private Long id;

    @NotBlank(message = "El nombre del cargo es obligatorio")
    @Size(max = 50, message = "Máximo 50 caracteres")
    @Column(nullable = false, unique = true, length = 50)
    private String nombre;

    /** Salario base del cargo: se propone al registrar un empleado con este cargo. */
    @NotNull(message = "El salario base es obligatorio")
    @Positive(message = "El salario debe ser mayor a 0")
    @Digits(integer = 10, fraction = 2, message = "Salario no válido")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal salario;

    public Cargo() { }

    public Cargo(String nombre, BigDecimal salario) {
        this.nombre = nombre;
        this.salario = salario;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public BigDecimal getSalario() { return salario; }
    public void setSalario(BigDecimal salario) { this.salario = salario; }
}
