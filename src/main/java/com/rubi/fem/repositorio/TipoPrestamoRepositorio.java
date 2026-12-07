package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.TipoPrestamo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TipoPrestamoRepositorio extends JpaRepository<TipoPrestamo, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    List<TipoPrestamo> findAllByOrderByIdAsc();
}
