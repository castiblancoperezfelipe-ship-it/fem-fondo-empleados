package com.rubi.fem.servicio;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.repositorio.CreditoRepositorio;
import com.rubi.fem.repositorio.CuotaRepositorio;
import com.rubi.fem.repositorio.TipoPrestamoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Reglas del negocio de créditos del FEM.
 * @Transactional: todo lo que se haga en el método se guarda junto (commit)
 * o no se guarda nada si hay un error (rollback).
 */
@Service
public class CreditoServicio {

    /** Un empleado puede deber hasta 3 veces lo que tiene ahorrado (en la sesión 3 se cambia por RN-05). */
    public static final int VECES_AHORRO = 3;

    private final CreditoRepositorio creditos;
    private final EmpleadoRepositorio empleados;
    private final CuotaRepositorio cuotas;
    private final ConsultasHibernate consultas;
    private final TipoPrestamoRepositorio tipos;

    public CreditoServicio(CreditoRepositorio creditos, EmpleadoRepositorio empleados,
                           CuotaRepositorio cuotas, ConsultasHibernate consultas,
                           TipoPrestamoRepositorio tipos) {
        this.creditos = creditos;
        this.empleados = empleados;
        this.cuotas = cuotas;
        this.consultas = consultas;
        this.tipos = tipos;
    }

    /** Cupo total: 3 veces lo ahorrado (sin descontar deudas). */
    public BigDecimal cupoMaximo(Long empleadoId) {
        return consultas.totalAhorradoPor(empleadoId).multiply(BigDecimal.valueOf(VECES_AHORRO));
    }

    /** Cupo que todavía puede pedir: cupo total menos lo que ya debe o tiene por aprobar. */
    public BigDecimal cupoDisponible(Long empleadoId) {
        return cupoMaximo(empleadoId)
                .subtract(consultas.deudaComprometidaPor(empleadoId))
                .max(BigDecimal.ZERO);
    }

    @Transactional
    public Credito solicitar(Long empleadoId, BigDecimal monto, Integer plazoMeses, Long tipoId) {
        if (empleadoId == null)
            throw new ReglaNegocioException("Selecciona el empleado que pide el préstamo");
        Empleado empleado = empleados.findById(empleadoId)
                .orElseThrow(() -> new IllegalArgumentException("El empleado no existe"));

        // RN-02: solo un empleado activo y afiliado al fondo puede solicitar un préstamo
        if (!empleado.isActivo())
            throw new ReglaNegocioException("El empleado está inactivo y no puede pedir préstamos");
        if (!empleado.isAfiliado())
            throw new ReglaNegocioException(empleado.getNombreCompleto()
                    + " no está afiliado al fondo; primero hay que afiliarlo");

        if (tipoId == null)
            throw new ReglaNegocioException("Selecciona el tipo de préstamo");
        TipoPrestamo tipo = tipos.findById(tipoId)
                .orElseThrow(() -> new ReglaNegocioException("El tipo de préstamo no existe"));
        if (monto == null || monto.signum() <= 0)
            throw new ReglaNegocioException("El monto debe ser mayor a 0");
        if (plazoMeses == null || plazoMeses < 1)
            throw new ReglaNegocioException("El plazo debe ser de al menos 1 mes");

        // RN-04: el monto y el plazo no pueden superar los parámetros del tipo de préstamo
        if (monto.compareTo(tipo.getMontoMax()) > 0)
            throw new ReglaNegocioException("El monto máximo para " + tipo.getNombre()
                    + " es $" + pesos(tipo.getMontoMax()));
        if (plazoMeses > tipo.getPlazoMax())
            throw new ReglaNegocioException("El plazo máximo para " + tipo.getNombre()
                    + " es de " + tipo.getPlazoMax() + " meses");

        BigDecimal disponible = cupoDisponible(empleadoId);
        if (monto.compareTo(disponible) > 0)
            throw new ReglaNegocioException("El monto supera el cupo disponible ($" + pesos(disponible)
                    + "). El cupo es " + VECES_AHORRO + " veces lo ahorrado, menos lo que ya debe o tiene por aprobar.");

        Credito credito = new Credito();
        credito.setEmpleado(empleado);
        credito.setMonto(monto.setScale(0, RoundingMode.HALF_UP));
        credito.setPlazoMeses(plazoMeses);
        credito.setTipo(tipo);
        credito.setTasaMensual(tipo.getTasa());     // el préstamo guarda la tasa vigente al solicitarlo
        credito.setFechaSolicitud(LocalDate.now());
        generarCuotas(credito);

        // Por el cascade = ALL, Hibernate guarda también todas las cuotas
        return creditos.save(credito);
    }

    /** Tabla de amortización con cuota fija (sistema francés). */
    public static void generarCuotas(Credito credito) {
        BigDecimal saldo = credito.getMonto();
        int n = credito.getPlazoMeses();
        double r = credito.getTasaMensual().doubleValue() / 100.0;
        double cuotaFija = (r == 0) ? saldo.doubleValue() / n
                : saldo.doubleValue() * r / (1 - Math.pow(1 + r, -n));
        BigDecimal valorCuota = BigDecimal.valueOf(cuotaFija).setScale(0, RoundingMode.HALF_UP);

        credito.getCuotas().clear();
        for (int i = 1; i <= n; i++) {
            BigDecimal interes = saldo.multiply(BigDecimal.valueOf(r)).setScale(0, RoundingMode.HALF_UP);
            // La última cuota cierra el saldo exacto; ninguna abona más capital del que se debe
            BigDecimal capital = (i == n) ? saldo : valorCuota.subtract(interes).min(saldo);
            saldo = saldo.subtract(capital);

            Cuota c = new Cuota();
            c.setNumero(i);
            c.setFechaVencimiento(credito.getFechaSolicitud().plusMonths(i));
            c.setInteres(interes);
            c.setCapital(capital);
            c.setValorCuota(capital.add(interes));
            c.setSaldoDespues(saldo);
            credito.agregarCuota(c);
        }
    }

    @Transactional
    public void cambiarEstado(Long creditoId, EstadoCredito nuevo) {
        Credito c = creditos.findById(creditoId)
                .orElseThrow(() -> new IllegalArgumentException("El crédito no existe"));
        if (c.getEstado() != EstadoCredito.SOLICITADO)
            throw new ReglaNegocioException("Solo se pueden aprobar o rechazar créditos en estado Solicitado");
        if (nuevo == EstadoCredito.APROBADO && !c.getEmpleado().isActivo())
            throw new ReglaNegocioException("No se puede aprobar: el empleado fue retirado del fondo");
        c.setEstado(nuevo);
        // No hace falta llamar a save(): Hibernate detecta el cambio (dirty checking)
        // y hace el UPDATE automáticamente al terminar la transacción.
    }

    @Transactional
    public Credito pagarCuota(Long cuotaId) {
        Cuota cuota = cuotas.findById(cuotaId)
                .orElseThrow(() -> new IllegalArgumentException("La cuota no existe"));
        Credito credito = cuota.getCredito();
        if (credito.getEstado() != EstadoCredito.APROBADO)
            throw new ReglaNegocioException("Solo se pagan cuotas de créditos aprobados");
        if (cuota.isPagada())
            throw new ReglaNegocioException("Esa cuota ya está pagada");

        boolean hayAnteriorPendiente = credito.getCuotas().stream()
                .anyMatch(c -> c.getNumero() < cuota.getNumero() && !c.isPagada());
        if (hayAnteriorPendiente)
            throw new ReglaNegocioException("Primero hay que pagar las cuotas anteriores");

        cuota.setPagada(true);
        cuota.setFechaPago(LocalDate.now());

        if (credito.getCuotas().stream().allMatch(Cuota::isPagada)) {
            credito.setEstado(EstadoCredito.PAGADO);
        }
        return credito;
    }

    /** Formato colombiano sin decimales: 1.234.567 */
    public static String pesos(BigDecimal valor) {
        return String.format(java.util.Locale.US, "%,.0f", valor).replace(',', '.');
    }
}
