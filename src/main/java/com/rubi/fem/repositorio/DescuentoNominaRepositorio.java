package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.DescuentoNomina;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DescuentoNominaRepositorio extends JpaRepository<DescuentoNomina, Long> {

    boolean existsByPeriodo(String periodo);

    @Query("""
           SELECT d FROM DescuentoNomina d JOIN FETCH d.empleado e LEFT JOIN FETCH d.prestamo p LEFT JOIN FETCH p.tipo
           WHERE d.periodo = :periodo
           ORDER BY e.apellidos, d.concepto, d.id
           """)
    List<DescuentoNomina> delPeriodo(@Param("periodo") String periodo);

    @Query("SELECT DISTINCT d.periodo FROM DescuentoNomina d ORDER BY d.periodo DESC")
    List<String> periodosGenerados();
}
