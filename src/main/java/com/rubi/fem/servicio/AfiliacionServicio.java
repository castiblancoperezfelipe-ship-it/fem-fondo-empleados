package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Afiliacion;
import com.rubi.fem.modelo.Aporte;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.TipoAporte;
import com.rubi.fem.repositorio.AfiliacionRepositorio;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Reglas del módulo del fondo: afiliación (RF-05) y aportes que actualizan
 * el saldo de ahorro (RF-06).
 */
@Service
public class AfiliacionServicio {

    private final AfiliacionRepositorio afiliaciones;
    private final EmpleadoRepositorio empleados;
    private final AporteRepositorio aportes;

    public AfiliacionServicio(AfiliacionRepositorio afiliaciones, EmpleadoRepositorio empleados,
                              AporteRepositorio aportes) {
        this.afiliaciones = afiliaciones;
        this.empleados = empleados;
        this.aportes = aportes;
    }

    @Transactional(readOnly = true)
    public Optional<Afiliacion> deEmpleado(Long empleadoId) {
        return afiliaciones.findByEmpleadoId(empleadoId);
    }

    @Transactional(readOnly = true)
    public List<Afiliacion> afiliadosActivos() {
        return afiliaciones.afiliadosActivos();
    }

    /** RF-05: afilia a un empleado activo, con su fecha de afiliación y su aporte mensual. */
    @Transactional
    public Afiliacion afiliar(Long empleadoId, LocalDate fecha, BigDecimal aporteMensual) {
        Empleado e = empleados.findById(empleadoId)
                .orElseThrow(() -> new IllegalArgumentException("El empleado #" + empleadoId + " no existe"));
        if (!e.isActivo())
            throw new ReglaNegocioException("Un empleado inactivo no se puede afiliar al fondo");
        if (afiliaciones.existsByEmpleadoId(empleadoId))
            throw new ReglaNegocioException(e.getNombreCompleto() + " ya está afiliado al fondo");
        if (fecha == null)
            throw new ReglaNegocioException("fechaAfiliacion", "Indica la fecha de afiliación");
        if (fecha.isAfter(LocalDate.now()))
            throw new ReglaNegocioException("fechaAfiliacion", "La fecha de afiliación no puede ser futura");
        validarAporte(aporteMensual, e);

        return afiliaciones.save(new Afiliacion(e, fecha, redondear(aporteMensual)));
    }

    /** Cambia el valor que el afiliado aporta cada mes. */
    @Transactional
    public Afiliacion cambiarAporteMensual(Long empleadoId, BigDecimal aporteMensual) {
        Afiliacion af = afiliaciones.findByEmpleadoId(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("El empleado no está afiliado al fondo"));
        validarAporte(aporteMensual, af.getEmpleado());
        af.setAporteMensual(redondear(aporteMensual));
        return af;
    }

    /**
     * RF-06: registra un aporte y lo suma al saldo de ahorro, todo en la misma transacción
     * (si algo falla, no queda ni el aporte ni el saldo cambiado).
     */
    @Transactional
    public Aporte registrarAporte(Long empleadoId, BigDecimal valor, TipoAporte tipo, LocalDate fecha) {
        if (empleadoId == null)
            throw new ReglaNegocioException("Selecciona el afiliado que hace el aporte");
        Afiliacion af = afiliaciones.findByEmpleadoId(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Ese empleado no está afiliado al fondo; primero hay que afiliarlo"));
        Empleado e = af.getEmpleado();
        if (!e.isActivo())
            throw new ReglaNegocioException(e.getNombreCompleto() + " está inactivo y no puede registrar aportes");
        if (tipo == null)
            throw new ReglaNegocioException("Selecciona el tipo de aporte");
        if (valor == null || valor.signum() <= 0)
            throw new ReglaNegocioException("El valor del aporte debe ser mayor a 0");
        if (fecha == null)
            throw new ReglaNegocioException("Indica la fecha del aporte");
        if (fecha.isAfter(LocalDate.now()))
            throw new ReglaNegocioException("La fecha del aporte no puede ser futura");
        if (fecha.isBefore(af.getFechaAfiliacion()))
            throw new ReglaNegocioException("La fecha del aporte no puede ser anterior a la afiliación ("
                    + af.getFechaAfiliacion() + ")");

        BigDecimal v = redondear(valor);
        af.abonar(v);                                   // UPDATE afiliacion SET saldo_ahorro = ...
        return aportes.save(new Aporte(e, v, fecha, tipo));   // INSERT aportes
    }

    private void validarAporte(BigDecimal aporte, Empleado e) {
        if (aporte == null || aporte.signum() <= 0)
            throw new ReglaNegocioException("aporteMensual", "El aporte mensual debe ser mayor a 0");
        if (aporte.compareTo(e.getSalario()) >= 0)
            throw new ReglaNegocioException("aporteMensual", "El aporte mensual debe ser menor que el salario");
    }

    private static BigDecimal redondear(BigDecimal valor) {
        return valor.setScale(0, RoundingMode.HALF_UP);
    }
}
