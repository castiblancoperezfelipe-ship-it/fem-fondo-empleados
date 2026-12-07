package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Asociado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AsociadoRepositorio extends JpaRepository<Asociado, Long> {

    boolean existsByCedula(String cedula);

    /** Consulta HQL/JPQL: se escribe sobre CLASES y ATRIBUTOS, no sobre tablas. */
    @Query("""
           SELECT a FROM Asociado a
           WHERE lower(a.nombres) LIKE lower(concat('%', :texto, '%'))
              OR lower(a.apellidos) LIKE lower(concat('%', :texto, '%'))
              OR a.cedula LIKE concat('%', :texto, '%')
           ORDER BY a.apellidos
           """)
    List<Asociado> buscar(@Param("texto") String texto);

    List<Asociado> findAllByOrderByApellidosAsc();
}
