package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Empleado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EmpleadoRepositorio extends JpaRepository<Empleado, Long> {

    // RN-01: documento y celular únicos (al editar se excluye al mismo empleado)
    boolean existsByDocumento(String documento);
    boolean existsByDocumentoAndIdNot(String documento, Long id);
    boolean existsByCelular(String celular);
    boolean existsByCelularAndIdNot(String celular, Long id);

    long countByCargoId(Long cargoId);

    /**
     * RF-03: búsqueda por documento o apellido (también por nombre, por comodidad).
     * Consulta JPQL parametrizada (:texto): nunca se concatena el texto del usuario en el SQL.
     */
    @Query("""
           SELECT e FROM Empleado e JOIN FETCH e.cargo
           WHERE lower(e.apellidos) LIKE lower(concat('%', :texto, '%'))
              OR lower(e.nombres)   LIKE lower(concat('%', :texto, '%'))
              OR e.documento        LIKE concat('%', :texto, '%')
           ORDER BY e.apellidos
           """)
    List<Empleado> buscar(@Param("texto") String texto);

    @Query("SELECT e FROM Empleado e JOIN FETCH e.cargo ORDER BY e.apellidos")
    List<Empleado> findAllByOrderByApellidosAsc();

    /** Empleados activos con un cargo dado (para encontrar al gerente que firma los préstamos). */
    @Query("SELECT e FROM Empleado e JOIN FETCH e.cargo c WHERE e.activo = true AND lower(c.nombre) = lower(:cargo) ORDER BY e.id")
    List<Empleado> activosConCargo(@Param("cargo") String cargo);
}
