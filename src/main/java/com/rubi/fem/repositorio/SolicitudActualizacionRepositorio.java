package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.SolicitudActualizacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitudActualizacionRepositorio extends JpaRepository<SolicitudActualizacion, Long> {

    List<SolicitudActualizacion> findByEmpleadoIdOrderByCreadaElDesc(Long empleadoId);

    List<SolicitudActualizacion> findByEmpleadoIdAndEstado(Long empleadoId, SolicitudActualizacion.Estado estado);
}
