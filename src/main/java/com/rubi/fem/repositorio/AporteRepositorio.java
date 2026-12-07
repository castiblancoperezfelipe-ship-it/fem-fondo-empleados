package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Aporte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AporteRepositorio extends JpaRepository<Aporte, Long> {

    /** JOIN FETCH: trae el aporte y su empleado en una sola consulta (evita el problema N+1). */
    @Query("SELECT a FROM Aporte a JOIN FETCH a.empleado ORDER BY a.fecha DESC, a.id DESC")
    List<Aporte> listarConEmpleado();
}
