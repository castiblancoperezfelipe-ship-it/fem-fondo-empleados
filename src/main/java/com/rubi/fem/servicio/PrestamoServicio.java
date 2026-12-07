package com.rubi.fem.servicio;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.repositorio.CuotaRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.PrestamoRepositorio;
import com.rubi.fem.repositorio.TipoPrestamoRepositorio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Reglas del negocio de préstamos (RF-09 a RF-12, RN-02 a RN-05).
 * @Transactional: todo lo que se haga en el método se guarda junto (commit)
 * o no se guarda nada si hay un error (rollback).
 */
@Service
public class PrestamoServicio {

    /** RN-05: el aporte mensual más las cuotas no pueden superar este porcentaje del salario. */
    public static final BigDecimal LIMITE_ENDEUDAMIENTO = new BigDecimal("0.50");

    /** Nombre del tipo que, por definición, siempre se descuenta por nómina. */
    public static final String TIPO_LIBRANZA = "Libranza";

    private final PrestamoRepositorio prestamos;
    private final EmpleadoRepositorio empleados;
    private final CuotaRepositorio cuotas;
    private final ConsultasHibernate consultas;
    private final TipoPrestamoRepositorio tipos;
    private final FirmaServicio firmaServicio;
    private final String cargoGerente;

    public PrestamoServicio(PrestamoRepositorio prestamos, EmpleadoRepositorio empleados,
                            CuotaRepositorio cuotas, ConsultasHibernate consultas,
                            TipoPrestamoRepositorio tipos, FirmaServicio firmaServicio,
                            @Value("${fem.firma.cargo-gerente:Gerente del fondo}") String cargoGerente) {
        this.prestamos = prestamos;
        this.empleados = empleados;
        this.cuotas = cuotas;
        this.consultas = consultas;
        this.tipos = tipos;
        this.firmaServicio = firmaServicio;
        this.cargoGerente = cargoGerente;
    }

    /* ======================= RN-05: capacidad de endeudamiento ======================= */

    /**
     * Resumen de la capacidad de un empleado.
     * limite = 50% del salario; comprometido = aporte mensual + cuotas actuales;
     * disponible = lo que todavía puede pagar de cuota cada mes.
     */
    public record Capacidad(BigDecimal limite, BigDecimal aporteMensual, BigDecimal cuotasActuales,
                            BigDecimal disponible) {
        public BigDecimal comprometido() { return aporteMensual.add(cuotasActuales); }
    }

    @Transactional(readOnly = true)
    public Capacidad capacidad(Long empleadoId) {
        Empleado e = empleados.findById(empleadoId)
                .orElseThrow(() -> new IllegalArgumentException("El empleado no existe"));
        return capacidad(e, null);
    }

    private Capacidad capacidad(Empleado e, Long exceptoPrestamo) {
        BigDecimal limite = e.getSalario().multiply(LIMITE_ENDEUDAMIENTO).setScale(0, RoundingMode.DOWN);
        BigDecimal aporte = e.isAfiliado() ? e.getAfiliacion().getAporteMensual() : BigDecimal.ZERO;
        BigDecimal cuotasActuales = consultas.cuotasComprometidasPor(e.getId(), exceptoPrestamo);
        BigDecimal disponible = limite.subtract(aporte).subtract(cuotasActuales).max(BigDecimal.ZERO);
        return new Capacidad(limite, aporte, cuotasActuales, disponible);
    }

    /** Lanza el error de RN-05 si la cuota nueva no cabe en la capacidad del empleado. */
    private void validarCapacidad(Empleado e, BigDecimal cuotaNueva, Long exceptoPrestamo) {
        Capacidad cap = capacidad(e, exceptoPrestamo);
        if (cuotaNueva.compareTo(cap.disponible()) > 0) {
            throw new ReglaNegocioException("Supera la capacidad de endeudamiento: la cuota de $" + pesos(cuotaNueva)
                    + " más el aporte ($" + pesos(cap.aporteMensual()) + ") y las cuotas actuales ($"
                    + pesos(cap.cuotasActuales()) + ") pasan del 50% del salario ($" + pesos(cap.limite())
                    + "). Puede pagar como máximo $" + pesos(cap.disponible()) + " de cuota.");
        }
    }

    /* ======================= RN-03: cuota fija (sistema francés) ======================= */

    /** cuota = monto * i / (1 - (1 + i)^(-n)), con i = tasa mensual en decimal y n = plazo. */
    public static BigDecimal calcularCuota(BigDecimal monto, BigDecimal tasaPorcentaje, int plazo) {
        double i = tasaPorcentaje.doubleValue() / 100.0;
        double cuota = (i == 0) ? monto.doubleValue() / plazo
                : monto.doubleValue() * i / (1 - Math.pow(1 + i, -plazo));
        return BigDecimal.valueOf(cuota).setScale(0, RoundingMode.HALF_UP);
    }

    /* ======================= RF-09: solicitar ======================= */

    @Transactional
    public Prestamo solicitar(Long empleadoId, BigDecimal monto, Integer plazoMeses, Long tipoId,
                              boolean descuentaNomina) {
        if (empleadoId == null)
            throw new ReglaNegocioException("Selecciona el empleado que pide el préstamo");
        Empleado empleado = empleados.findById(empleadoId)
                .orElseThrow(() -> new IllegalArgumentException("El empleado no existe"));

        // RN-02: solo un empleado activo y afiliado al fondo puede solicitar un préstamo
        validarActivoYAfiliado(empleado);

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

        // RN-03: cuota fija; RN-05 / RF-10: debe caber en la capacidad de endeudamiento
        BigDecimal montoRedondeado = monto.setScale(0, RoundingMode.HALF_UP);
        BigDecimal cuota = calcularCuota(montoRedondeado, tipo.getTasa(), plazoMeses);
        validarCapacidad(empleado, cuota, null);

        Prestamo p = new Prestamo();
        p.setEmpleado(empleado);
        p.setTipo(tipo);
        p.setMonto(montoRedondeado);
        p.setPlazoMeses(plazoMeses);
        p.setTasaMensual(tipo.getTasa());       // el préstamo guarda la tasa vigente al solicitarlo
        // RF-12: la libranza siempre se descuenta por nómina
        p.setDescuentaNomina(esLibranza(tipo) || descuentaNomina);
        p.setFechaSolicitud(LocalDate.now());
        generarCuotas(p);                       // RF-11: plan de pagos

        // Por el cascade = ALL, Hibernate guarda también el plan de pagos
        return prestamos.save(p);
    }

    /* ======================= RF-11: plan de pagos ======================= */

    /**
     * Tabla de amortización con cuota fija (sistema francés), mes a mes:
     * interés = saldo * i; abono = cuota - interés; saldo = saldo - abono.
     */
    public static void generarCuotas(Prestamo p) {
        BigDecimal saldo = p.getMonto();
        int n = p.getPlazoMeses();
        BigDecimal i = p.getTasaMensual().divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        BigDecimal valorCuota = calcularCuota(p.getMonto(), p.getTasaMensual(), n);
        p.setCuotaMensual(valorCuota);

        p.getCuotas().clear();
        for (int k = 1; k <= n; k++) {
            BigDecimal interes = saldo.multiply(i).setScale(0, RoundingMode.HALF_UP);
            // La última cuota cierra el saldo exacto; ninguna abona más capital del que se debe
            BigDecimal abono = (k == n) ? saldo : valorCuota.subtract(interes).min(saldo);
            saldo = saldo.subtract(abono);

            Cuota c = new Cuota();
            c.setNumero(k);
            c.setFechaVencimiento(p.getFechaSolicitud().plusMonths(k));
            c.setInteres(interes);
            c.setCapital(abono);
            c.setValorCuota(abono.add(interes));
            c.setSaldoDespues(saldo);
            p.agregarCuota(c);
        }
    }

    /* ======================= Cambios de estado ======================= */

    /* ======================= RN-08: doble firma ======================= */

    public static String descripcion(Long prestamoId) {
        return "el prestamo #" + prestamoId;
    }

    /**
     * RF-17 y RF-18: con el documento del préstamo generado, envía el código al empleado.
     * Un préstamo NO se aprueba con un botón: se aprueba solo cuando firman el empleado y
     * después el gerente (RN-08). La aprobación la hace FlujoFirmaServicio.
     */
    @Transactional
    public Firma iniciarFirmas(Long prestamoId) {
        Prestamo p = validarFirmaEmpleado(prestamoId);
        gerentePara(p);           // si no hay gerente que firme, se avisa desde ya
        return firmaServicio.generar(Firma.TipoDocumento.PRESTAMO, p.getId(), Firma.Firmante.EMPLEADO,
                p.getEmpleado().getNombreCompleto(), p.getEmpleado().getCelular(), descripcion(p.getId()));
    }

    /*
     * Las validaciones de abajo NO son @Transactional a propósito: se ejecutan dentro de la
     * transacción de FlujoFirmaServicio ANTES de revisar el código. Si una falla, no se
     * gasta el código ni se marca la transacción para deshacer.
     */

    /** Antes de que firme el empleado: el préstamo sigue solicitado y todavía cumple RN-02 y RN-05. */
    public Prestamo validarFirmaEmpleado(Long prestamoId) {
        Prestamo p = buscar(prestamoId);
        validarSolicitado(p);
        if (firmaServicio.firmo(Firma.TipoDocumento.PRESTAMO, p.getId(), Firma.Firmante.EMPLEADO))
            throw new ReglaNegocioException("El empleado ya firmó este préstamo; falta la firma del gerente");
        validarActivoYAfiliado(p.getEmpleado());
        validarCapacidad(p.getEmpleado(), p.getCuotaMensual(), p.getId());
        return p;
    }

    /** Antes de que firme el gerente: el empleado ya firmó y se vuelven a validar RN-02 y RN-05 (RF-10). */
    public Prestamo validarFirmaGerente(Long prestamoId) {
        Prestamo p = buscar(prestamoId);
        validarSolicitado(p);
        if (!firmaServicio.firmo(Firma.TipoDocumento.PRESTAMO, p.getId(), Firma.Firmante.EMPLEADO))
            throw new ReglaNegocioException("Primero debe firmar el empleado");
        validarActivoYAfiliado(p.getEmpleado());
        validarCapacidad(p.getEmpleado(), p.getCuotaMensual(), p.getId());
        return p;
    }

    /** RF-19: después de la firma del empleado se envía el código al gerente. */
    public Firma enviarCodigoGerente(Prestamo p) {
        Empleado g = gerentePara(p);
        return firmaServicio.generar(Firma.TipoDocumento.PRESTAMO, p.getId(), Firma.Firmante.GERENTE,
                g.getNombreCompleto(), g.getCelular(), descripcion(p.getId()));
    }

    /** RN-08: solo se llama cuando ya están las dos firmas. */
    public void aprobarConFirmas(Prestamo p) {
        p.setEstado(EstadoPrestamo.APROBADO);
        // No hace falta llamar a save(): Hibernate detecta el cambio (dirty checking)
    }

    /** El gerente es el empleado activo con el cargo configurado en fem.firma.cargo-gerente. */
    public Empleado gerentePara(Prestamo p) {
        List<Empleado> candidatos = empleados.activosConCargo(cargoGerente);
        return candidatos.stream()
                .filter(g -> !g.getId().equals(p.getEmpleado().getId()))   // nadie aprueba su propio préstamo
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException(candidatos.isEmpty()
                        ? "No hay un empleado activo con el cargo \"" + cargoGerente + "\" para firmar como gerente"
                        : "El gerente no puede aprobar su propio préstamo y no hay otro empleado con el cargo \""
                          + cargoGerente + "\""));
    }

    @Transactional(readOnly = true)
    public List<Firma> firmas(Long prestamoId) {
        return firmaServicio.deDocumento(Firma.TipoDocumento.PRESTAMO, prestamoId);
    }

    @Transactional(readOnly = true)
    public boolean firmadoPorAmbos(Long prestamoId) {
        return firmaServicio.firmo(Firma.TipoDocumento.PRESTAMO, prestamoId, Firma.Firmante.EMPLEADO)
                && firmaServicio.firmo(Firma.TipoDocumento.PRESTAMO, prestamoId, Firma.Firmante.GERENTE);
    }

    @Transactional
    public Prestamo rechazar(Long prestamoId) {
        Prestamo p = buscar(prestamoId);
        if (p.getEstado() != EstadoPrestamo.SOLICITADO)
            throw new ReglaNegocioException("Solo se pueden rechazar préstamos en estado Solicitado");
        p.setEstado(EstadoPrestamo.RECHAZADO);
        firmaServicio.vencerPendientes(Firma.TipoDocumento.PRESTAMO, p.getId());   // los códigos enviados ya no sirven
        return p;
    }

    /** RF-12: marcar o desmarcar el descuento por nómina (la libranza siempre se descuenta). */
    @Transactional
    public Prestamo cambiarDescuentoNomina(Long prestamoId, boolean descuenta) {
        Prestamo p = buscar(prestamoId);
        if (p.getEstado() == EstadoPrestamo.PAGADO || p.getEstado() == EstadoPrestamo.RECHAZADO)
            throw new ReglaNegocioException("El préstamo está " + p.getEstado().getEtiqueta().toLowerCase()
                    + "; ya no se puede cambiar el descuento por nómina");
        if (!descuenta && esLibranza(p.getTipo()))
            throw new ReglaNegocioException("Un préstamo de libranza siempre se descuenta por nómina");
        p.setDescuentaNomina(descuenta);
        return p;
    }

    /** Paga la siguiente cuota: el préstamo pasa a "en pago" y, con la última, a "pagado". */
    @Transactional
    public Prestamo pagarCuota(Long cuotaId) {
        Cuota cuota = cuotas.findById(cuotaId)
                .orElseThrow(() -> new IllegalArgumentException("La cuota no existe"));
        Prestamo p = cuota.getPrestamo();
        if (!p.isVigente())
            throw new ReglaNegocioException("Solo se pagan cuotas de préstamos aprobados o en pago");
        if (cuota.isPagada())
            throw new ReglaNegocioException("Esa cuota ya está pagada");

        boolean hayAnteriorPendiente = p.getCuotas().stream()
                .anyMatch(c -> c.getNumero() < cuota.getNumero() && !c.isPagada());
        if (hayAnteriorPendiente)
            throw new ReglaNegocioException("Primero hay que pagar las cuotas anteriores");

        cuota.setPagada(true);
        cuota.setFechaPago(LocalDate.now());

        p.setEstado(p.getCuotas().stream().allMatch(Cuota::isPagada)
                ? EstadoPrestamo.PAGADO : EstadoPrestamo.EN_PAGO);
        return p;
    }

    /* ======================= utilidades ======================= */

    private static void validarSolicitado(Prestamo p) {
        if (p.getEstado() != EstadoPrestamo.SOLICITADO)
            throw new ReglaNegocioException("El préstamo está " + p.getEstado().getEtiqueta().toLowerCase()
                    + "; solo se firman préstamos solicitados");
    }

    public Prestamo buscar(Long id) {
        return prestamos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El préstamo #" + id + " no existe"));
    }

    private static void validarActivoYAfiliado(Empleado e) {
        if (!e.isActivo())
            throw new ReglaNegocioException(e.getNombreCompleto() + " está inactivo y no puede tener préstamos");
        if (!e.isAfiliado())
            throw new ReglaNegocioException(e.getNombreCompleto() + " no está afiliado al fondo; primero hay que afiliarlo");
    }

    private static boolean esLibranza(TipoPrestamo t) {
        return TIPO_LIBRANZA.equalsIgnoreCase(t.getNombre());
    }

    /** Formato colombiano sin decimales: 1.234.567 */
    public static String pesos(BigDecimal valor) {
        return String.format(java.util.Locale.US, "%,.0f", valor).replace(',', '.');
    }
}
