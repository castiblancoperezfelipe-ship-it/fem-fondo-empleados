package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.EstadoCredito;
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
     * (cuotas sin pagar de créditos aprobados). Navega cuota -> crédito en el HQL.
     */
    public BigDecimal carteraVigente() {
        return cero(session()
                .createQuery("""
                        SELECT SUM(q.capital) FROM Cuota q
                        WHERE q.pagada = false AND q.credito.estado = :estado
                        """, BigDecimal.class)
                .setParameter("estado", EstadoCredito.APROBADO)
                .getSingleResult());
    }

    /**
     * Dinero que un empleado ya tiene comprometido con el fondo:
     * capital pendiente de sus créditos aprobados + monto de los que están por aprobar.
     * Se resta del cupo para que no pueda endeudarse sin límite pidiendo varios créditos.
     */
    public BigDecimal deudaComprometidaPor(Long empleadoId) {
        BigDecimal pendienteAprobados = session()
                .createQuery("""
                        SELECT SUM(q.capital) FROM Cuota q
                        WHERE q.pagada = false
                          AND q.credito.estado = :aprobado
                          AND q.credito.empleado.id = :id
                        """, BigDecimal.class)
                .setParameter("aprobado", EstadoCredito.APROBADO)
                .setParameter("id", empleadoId)
                .getSingleResult();
        BigDecimal solicitados = session()
                .createQuery("""
                        SELECT SUM(c.monto) FROM Credito c
                        WHERE c.estado = :solicitado AND c.empleado.id = :id
                        """, BigDecimal.class)
                .setParameter("solicitado", EstadoCredito.SOLICITADO)
                .setParameter("id", empleadoId)
                .getSingleResult();
        return cero(pendienteAprobados).add(cero(solicitados));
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

    /** Cartera por tipo de préstamo: cantidad y monto de créditos aprobados. */
    public List<Object[]> carteraPorTipo() {
        return session()
                .createQuery("""
                        SELECT c.tipo.nombre, COUNT(c), SUM(c.monto)
                        FROM Credito c
                        WHERE c.estado = :estado
                        GROUP BY c.tipo.nombre
                        ORDER BY SUM(c.monto) DESC
                        """, Object[].class)
                .setParameter("estado", EstadoCredito.APROBADO)
                .getResultList();
    }

    /** Número de empleados activos. */
    public Long empleadosActivos() {
        return session()
                .createQuery("SELECT COUNT(a) FROM Empleado a WHERE a.activo = true", Long.class)
                .getSingleResult();
    }
}
