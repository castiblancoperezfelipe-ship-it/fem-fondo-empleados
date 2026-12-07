package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Prestamo;
import com.rubi.fem.modelo.EstadoPrestamo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PrestamoRepositorio extends JpaRepository<Prestamo, Long> {

    @Query("SELECT c FROM Prestamo c JOIN FETCH c.empleado ORDER BY c.fechaSolicitud DESC, c.id DESC")
    List<Prestamo> listarConEmpleado();

    long countByEstado(EstadoPrestamo estado);
}
