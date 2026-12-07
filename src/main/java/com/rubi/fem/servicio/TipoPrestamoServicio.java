package com.rubi.fem.servicio;

import com.rubi.fem.modelo.TipoPrestamo;
import com.rubi.fem.repositorio.TipoPrestamoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.List;

/**
 * RF-08: parametrización de los tipos de préstamo.
 * Cambiar un parámetro solo afecta a los préstamos nuevos: cada préstamo guarda
 * la tasa con que se calculó.
 */
@Service
public class TipoPrestamoServicio {

    private final TipoPrestamoRepositorio tipos;

    public TipoPrestamoServicio(TipoPrestamoRepositorio tipos) {
        this.tipos = tipos;
    }

    @Transactional(readOnly = true)
    public List<TipoPrestamo> listar() {
        return tipos.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public TipoPrestamo buscar(Long id) {
        return tipos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El tipo de préstamo #" + id + " no existe"));
    }

    @Transactional
    public TipoPrestamo guardar(TipoPrestamo datos) {
        boolean repetido = datos.getId() == null
                ? tipos.existsByNombreIgnoreCase(datos.getNombre())
                : tipos.existsByNombreIgnoreCaseAndIdNot(datos.getNombre(), datos.getId());
        if (repetido)
            throw new ReglaNegocioException("nombre", "Ya existe un tipo de préstamo con ese nombre");

        TipoPrestamo t = datos.getId() == null ? new TipoPrestamo() : buscar(datos.getId());
        t.setNombre(datos.getNombre());
        t.setMontoMax(datos.getMontoMax().setScale(0, RoundingMode.HALF_UP));
        t.setPlazoMax(datos.getPlazoMax());
        t.setTasa(datos.getTasa());
        return t.getId() == null ? tipos.save(t) : t;
    }
}
