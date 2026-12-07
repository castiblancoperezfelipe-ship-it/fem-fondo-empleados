package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.DescuentoNomina;
import com.rubi.fem.modelo.EstadoPrestamo;
import com.rubi.fem.modelo.Firma;
import com.rubi.fem.modelo.Prestamo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * ============================================================
 *  HIBERNATE "A LA VISTA"
 *  Aquí no usamos los repositorios automáticos de Spring:
 *  sacamos la Session de Hibernate y escribimos HQL a mano.
 *  Ideal para explicar en la exposición cómo trabaja el ORM.
 * ============================================================
 */
@Repository
@Transactional(readOnly = true)
public class ConsultasHibernate {

    @PersistenceContext
    private EntityManager entityManager;

    /** Obtiene la Session nativa de Hibernate a partir del EntityManager de JPA. */
    private Session session() {
        return entityManager.unwrap(Session.class);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;   // SUM devuelve null si no hay filas
    }

    /** Total ahorrado en el fondo (suma de los saldos de ahorro de los afiliados). */
    public BigDecimal totalAhorrado() {
        return cero(session()
                .createQuery("SELECT SUM(af.saldoAhorro) FROM Afiliacion af", BigDecimal.class)
                .getSingleResult());
    }

    /** Saldo de ahorro de un empleado (0 si no está afiliado). Usa un parámetro con nombre (:id). */
    public BigDecimal totalAhorradoPor(Long empleadoId) {
        return cero(session()
                .createQuery("SELECT af.saldoAhorro FROM Afiliacion af WHERE af.empleado.id = :id", BigDecimal.class)
                .setParameter("id", empleadoId)
                .uniqueResultOptional().orElse(null));
    }

    /**
     * Cartera vigente: capital que los empleados todavía le deben al fondo
     * (cuotas sin pagar de préstamos aprobados o en pago). Navega cuota -> préstamo en el HQL.
     */
    public BigDecimal carteraVigente() {
        return cero(session()
                .createQuery("""
                        SELECT SUM(q.capital) FROM Cuota q
                        WHERE q.pagada = false AND q.prestamo.estado IN (:vigentes)
                        """, BigDecimal.class)
                .setParameterList("vigentes", List.of(EstadoPrestamo.APROBADO, EstadoPrestamo.EN_PAGO))
                .getSingleResult());
    }

    /**
     * RN-05: suma de las cuotas mensuales que un empleado ya tiene comprometidas
     * (préstamos solicitados, aprobados o en pago). Se excluye un préstamo si se indica
     * (útil al re-validar ese mismo préstamo antes de aprobarlo).
     */
    public BigDecimal cuotasComprometidasPor(Long empleadoId, Long excepto) {
        return cero(session()
                .createQuery("""
                        SELECT SUM(p.cuotaMensual) FROM Prestamo p
                        WHERE p.empleado.id = :id
                          AND p.estado IN (:estados)
                          AND p.id <> :excepto
                        """, BigDecimal.class)
                .setParameter("id", empleadoId)
                .setParameterList("estados", List.of(EstadoPrestamo.SOLICITADO, EstadoPrestamo.APROBADO, EstadoPrestamo.EN_PAGO))
                .setParameter("excepto", excepto == null ? -1L : excepto)   // -1: no excluye ninguno
                .getSingleResult());
    }

    /** Ahorro agrupado por cargo (GROUP BY navegando aporte -> empleado -> cargo). */
    public List<Object[]> ahorroPorCargo() {
        return session()
                .createQuery("""
                        SELECT a.empleado.cargo.nombre, SUM(a.valor)
                        FROM Aporte a
                        GROUP BY a.empleado.cargo.nombre
                        ORDER BY SUM(a.valor) DESC
                        """, Object[].class)
                .getResultList();
    }

    /** Cartera por tipo de préstamo: cantidad y monto de préstamos aprobados o en pago. */
    public List<Object[]> carteraPorTipo() {
        return session()
                .createQuery("""
                        SELECT c.tipo.nombre, COUNT(c), SUM(c.monto)
                        FROM Prestamo c
                        WHERE c.estado IN (:estados)
                        GROUP BY c.tipo.nombre
                        ORDER BY SUM(c.monto) DESC
                        """, Object[].class)
                .setParameterList("estados", List.of(EstadoPrestamo.APROBADO, EstadoPrestamo.EN_PAGO))
                .getResultList();
    }

    /** Número de empleados activos. */
    public Long empleadosActivos() {
        return session()
                .createQuery("SELECT COUNT(a) FROM Empleado a WHERE a.activo = true", Long.class)
                .getSingleResult();
    }

    /* =====================================================================
     *  Sesión 5: reportes (RF-22, RF-23) y consultas de la sección 6.2
     *  Todas usan parámetros (:nombre); nunca se concatena texto en el HQL.
     * ===================================================================== */

    private static final List<EstadoPrestamo> VIGENTES = List.of(EstadoPrestamo.APROBADO, EstadoPrestamo.EN_PAGO);

    /**
     * 6.2 (1): empleados activos con el total de sus cuotas mensuales (préstamos aprobados o en pago).
     * LEFT JOIN ... ON: también salen los que no tienen préstamos (con 0).
     * Fila: [id, nombre completo, salario, total cuotas]. El porcentaje lo calcula el controlador.
     */
    public List<Object[]> cuotasVsSalario() {
        return session()
                .createQuery("""
                        SELECT e.id, concat(e.nombres, ' ', e.apellidos), e.salario, COALESCE(SUM(p.cuotaMensual), 0)
                        FROM Empleado e
                        LEFT JOIN e.prestamos p ON p.estado IN (:vigentes)
                        WHERE e.activo = true
                        GROUP BY e.id, e.nombres, e.apellidos, e.salario
                        ORDER BY COALESCE(SUM(p.cuotaMensual), 0) DESC, e.apellidos
                        """, Object[].class)
                .setParameterList("vigentes", VIGENTES)
                .getResultList();
    }

    /**
     * 6.2 (2) y RF-22: total de descuentos por nómina de un período, por empleado.
     * Fila: [id, nombre completo, aporte, cuotas, total]. CASE WHEN separa los conceptos.
     */
    public List<Object[]> descuentosPorEmpleado(String periodo) {
        return session()
                .createQuery("""
                        SELECT d.empleado.id, concat(d.empleado.nombres, ' ', d.empleado.apellidos),
                               SUM(CASE WHEN d.concepto = :aporte THEN d.valor ELSE 0 END),
                               SUM(CASE WHEN d.concepto = :cuota  THEN d.valor ELSE 0 END),
                               SUM(d.valor)
                        FROM DescuentoNomina d
                        WHERE d.periodo = :periodo
                        GROUP BY d.empleado.id, d.empleado.nombres, d.empleado.apellidos
                        ORDER BY d.empleado.apellidos
                        """, Object[].class)
                .setParameter("aporte", DescuentoNomina.Concepto.APORTE)
                .setParameter("cuota", DescuentoNomina.Concepto.CUOTA)
                .setParameter("periodo", periodo)
                .getResultList();
    }

    /** RF-22: total recaudado en el período. */
    public BigDecimal totalRecaudadoPeriodo(String periodo) {
        return cero(session()
                .createQuery("SELECT SUM(d.valor) FROM DescuentoNomina d WHERE d.periodo = :periodo", BigDecimal.class)
                .setParameter("periodo", periodo)
                .getSingleResult());
    }

    /** RF-23: préstamos por tipo y estado. Fila: [tipo, estado, cantidad, monto]. */
    public List<Object[]> prestamosPorTipoYEstado() {
        return session()
                .createQuery("""
                        SELECT p.tipo.nombre, p.estado, COUNT(p), SUM(p.monto)
                        FROM Prestamo p
                        GROUP BY p.tipo.nombre, p.estado
                        ORDER BY p.tipo.nombre
                        """, Object[].class)
                .getResultList();
    }

    /**
     * 6.2 (3a): préstamos aprobados CON LAS DOS FIRMAS. Usa subconsultas EXISTS sobre la
     * tabla firma (relación polimórfica: doc_tipo + referencia_id).
     */
    public List<Prestamo> prestamosConDosFirmas() {
        return session()
                .createQuery("""
                        SELECT p FROM Prestamo p JOIN FETCH p.empleado JOIN FETCH p.tipo
                        WHERE p.estado IN (:aprobados)
                          AND EXISTS (SELECT 1 FROM Firma f WHERE f.docTipo = :doc AND f.referenciaId = p.id
                                      AND f.firmante = :empleado AND f.estado = :firmado)
                          AND EXISTS (SELECT 1 FROM Firma f WHERE f.docTipo = :doc AND f.referenciaId = p.id
                                      AND f.firmante = :gerente AND f.estado = :firmado)
                        ORDER BY p.id
                        """, Prestamo.class)
                .setParameterList("aprobados", List.of(EstadoPrestamo.APROBADO, EstadoPrestamo.EN_PAGO, EstadoPrestamo.PAGADO))
                .setParameter("doc", Firma.TipoDocumento.PRESTAMO)
                .setParameter("empleado", Firma.Firmante.EMPLEADO)
                .setParameter("gerente", Firma.Firmante.GERENTE)
                .setParameter("firmado", Firma.Estado.FIRMADO)
                .getResultList();
    }

    /**
     * 6.2 (3b): préstamos pendientes de firma (solicitados). Fila: [préstamo, firmó empleado (0/1)].
     */
    public List<Object[]> prestamosPendientesDeFirma() {
        return session()
                .createQuery("""
                        SELECT p,
                               (SELECT COUNT(f) FROM Firma f WHERE f.docTipo = :doc AND f.referenciaId = p.id
                                       AND f.firmante = :empleado AND f.estado = :firmado)
                        FROM Prestamo p JOIN FETCH p.empleado JOIN FETCH p.tipo
                        WHERE p.estado = :solicitado
                        ORDER BY p.id
                        """, Object[].class)
                .setParameter("doc", Firma.TipoDocumento.PRESTAMO)
                .setParameter("empleado", Firma.Firmante.EMPLEADO)
                .setParameter("firmado", Firma.Estado.FIRMADO)
                .setParameter("solicitado", EstadoPrestamo.SOLICITADO)
                .getResultList();
    }

    /**
     * 6.2 (4): total recaudado por tipo de préstamo = cuotas pagadas (por nómina o pago directo).
     * Fila: [tipo, cuotas pagadas, total recaudado, de eso intereses].
     */
    public List<Object[]> recaudadoPorTipo() {
        return session()
                .createQuery("""
                        SELECT q.prestamo.tipo.nombre, COUNT(q), SUM(q.valorCuota), SUM(q.interes)
                        FROM Cuota q
                        WHERE q.pagada = true
                        GROUP BY q.prestamo.tipo.nombre
                        ORDER BY SUM(q.valorCuota) DESC
                        """, Object[].class)
                .getResultList();
    }
}
