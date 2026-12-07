package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Afiliacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AfiliacionRepositorio extends JpaRepository<Afiliacion, Long> {

    Optional<Afiliacion> findByEmpleadoId(Long empleadoId);

    boolean existsByEmpleadoId(Long empleadoId);

    /** Afiliados activos (para el formulario de aportes y de préstamos). */
    @Query("""
           SELECT af FROM Afiliacion af JOIN FETCH af.empleado e JOIN FETCH e.cargo
           WHERE e.activo = true
           ORDER BY e.apellidos
           """)
    List<Afiliacion> afiliadosActivos();
}
