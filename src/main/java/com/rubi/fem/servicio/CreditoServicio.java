package com.rubi.fem.servicio;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.AsociadoRepositorio;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.repositorio.CreditoRepositorio;
import com.rubi.fem.repositorio.CuotaRepositorio;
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

    /** Un asociado puede deber hasta 3 veces lo que tiene ahorrado. */
    public static final int VECES_AHORRO = 3;
    public static final int PLAZO_MIN = 1;
    public static final int PLAZO_MAX = 36;

    private final CreditoRepositorio creditos;
    private final AsociadoRepositorio asociados;
    private final CuotaRepositorio cuotas;
    private final ConsultasHibernate consultas;

    public CreditoServicio(CreditoRepositorio creditos, AsociadoRepositorio asociados,
                           CuotaRepositorio cuotas, ConsultasHibernate consultas) {
        this.creditos = creditos;
        this.asociados = asociados;
        this.cuotas = cuotas;
        this.consultas = consultas;
    }

    /** Tasa mensual según la línea de crédito. */
    public static BigDecimal tasaPara(LineaCredito linea) {
        return switch (linea) {
            case LIBRE_INVERSION -> new BigDecimal("1.50");
            case EDUCACION       -> new BigDecimal("0.90");
            case PRODUCTOS_RUBI  -> new BigDecimal("0.50");
        };
    }

    /** Cupo total: 3 veces lo ahorrado (sin descontar deudas). */
    public BigDecimal cupoMaximo(Long asociadoId) {
        return consultas.totalAhorradoPor(asociadoId).multiply(BigDecimal.valueOf(VECES_AHORRO));
    }

    /** Cupo que todavía puede pedir: cupo total menos lo que ya debe o tiene por aprobar. */
    public BigDecimal cupoDisponible(Long asociadoId) {
        return cupoMaximo(asociadoId)
                .subtract(consultas.deudaComprometidaPor(asociadoId))
                .max(BigDecimal.ZERO);
    }

    @Transactional
    public Credito solicitar(Long asociadoId, BigDecimal monto, Integer plazoMeses, LineaCredito linea) {
        if (asociadoId == null)
            throw new ReglaNegocioException("Selecciona el asociado que pide el crédito");
        Asociado asociado = asociados.findById(asociadoId)
                .orElseThrow(() -> new IllegalArgumentException("El asociado no existe"));

        if (!asociado.isActivo())
            throw new ReglaNegocioException("El asociado está retirado y no puede pedir créditos");
        if (linea == null)
            throw new ReglaNegocioException("Selecciona la línea de crédito");
        if (monto == null || monto.signum() <= 0)
            throw new ReglaNegocioException("El monto debe ser mayor a 0");
        if (plazoMeses == null || plazoMeses < PLAZO_MIN || plazoMeses > PLAZO_MAX)
            throw new ReglaNegocioException("El plazo debe estar entre " + PLAZO_MIN + " y " + PLAZO_MAX + " meses");

        BigDecimal disponible = cupoDisponible(asociadoId);
        if (monto.compareTo(disponible) > 0)
            throw new ReglaNegocioException("El monto supera el cupo disponible ($" + pesos(disponible)
                    + "). El cupo es " + VECES_AHORRO + " veces lo ahorrado, menos lo que ya debe o tiene por aprobar.");

        Credito credito = new Credito();
        credito.setAsociado(asociado);
        credito.setMonto(monto.setScale(0, RoundingMode.HALF_UP));
        credito.setPlazoMeses(plazoMeses);
        credito.setLinea(linea);
        credito.setTasaMensual(tasaPara(linea));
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
        if (nuevo == EstadoCredito.APROBADO && !c.getAsociado().isActivo())
            throw new ReglaNegocioException("No se puede aprobar: el asociado fue retirado del fondo");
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
