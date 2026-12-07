package com.rubi.fem.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/**
 * ENTIDAD: Tipo de préstamo (RF-08): Vehículo, Libre destinación, Educativo, Libranza.
 * Cada tipo define el monto máximo, el plazo máximo y la tasa mensual (RN-04).
 * 1 tipo -> N préstamos.
 */
@Entity
@Table(name = "tipo_prestamo")
public class TipoPrestamo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo")
    private Long id;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 30, message = "Máximo 30 caracteres")
    @Column(nullable = false, unique = true, length = 30)
    private String nombre;

    @NotNull(message = "El monto máximo es obligatorio")
    @Positive(message = "El monto máximo debe ser mayor a 0")
    @Digits(integer = 10, fraction = 2, message = "Monto no válido")
    @Column(name = "monto_max", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoMax;

    @NotNull(message = "El plazo máximo es obligatorio")
    @Min(value = 1, message = "El plazo máximo debe ser al menos 1 mes")
    @Max(value = 120, message = "El plazo máximo no puede pasar de 120 meses")
    @Column(name = "plazo_max", nullable = false)
    private Integer plazoMax;

    /** Tasa mensual en porcentaje: 1.2 = 1,2% mensual. */
    @NotNull(message = "La tasa es obligatoria")
    @DecimalMin(value = "0.00", message = "La tasa no puede ser negativa")
    @DecimalMax(value = "10.00", message = "La tasa mensual no puede pasar del 10%")
    @Digits(integer = 3, fraction = 2, message = "Usa máximo 2 decimales (ej: 1.25)")
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal tasa;

    public TipoPrestamo() { }

    public TipoPrestamo(String nombre, BigDecimal montoMax, Integer plazoMax, BigDecimal tasa) {
        this.nombre = nombre;
        this.montoMax = montoMax;
        this.plazoMax = plazoMax;
        this.tasa = tasa;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public BigDecimal getMontoMax() { return montoMax; }
    public void setMontoMax(BigDecimal montoMax) { this.montoMax = montoMax; }
    public Integer getPlazoMax() { return plazoMax; }
    public void setPlazoMax(Integer plazoMax) { this.plazoMax = plazoMax; }
    public BigDecimal getTasa() { return tasa; }
    public void setTasa(BigDecimal tasa) { this.tasa = tasa; }
}
