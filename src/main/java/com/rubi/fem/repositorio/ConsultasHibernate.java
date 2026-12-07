package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.EstadoPrestamo;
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
}
