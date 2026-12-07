package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Credito;
import com.rubi.fem.modelo.EstadoCredito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CreditoRepositorio extends JpaRepository<Credito, Long> {

    @Query("SELECT c FROM Credito c JOIN FETCH c.asociado ORDER BY c.fechaSolicitud DESC, c.id DESC")
    List<Credito> listarConAsociado();

    long countByEstado(EstadoCredito estado);
}
