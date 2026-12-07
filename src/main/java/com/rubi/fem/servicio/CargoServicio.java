package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Cargo;
import com.rubi.fem.repositorio.CargoRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reglas del módulo de cargos (RF-02). */
@Service
public class CargoServicio {

    private final CargoRepositorio cargos;
    private final EmpleadoRepositorio empleados;

    public CargoServicio(CargoRepositorio cargos, EmpleadoRepositorio empleados) {
        this.cargos = cargos;
        this.empleados = empleados;
    }

    @Transactional(readOnly = true)
    public List<Cargo> listar() {
        return cargos.findAllByOrderByNombreAsc();
    }

    /** Cuántos empleados tiene cada cargo (para la tabla de cargos). */
    @Transactional(readOnly = true)
    public Map<Long, Long> empleadosPorCargo() {
        Map<Long, Long> conteo = new LinkedHashMap<>();
        for (Cargo c : listar()) conteo.put(c.getId(), empleados.countByCargoId(c.getId()));
        return conteo;
    }

    @Transactional(readOnly = true)
    public Cargo buscar(Long id) {
        return cargos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El cargo #" + id + " no existe"));
    }

    /** Crea o edita un cargo. El nombre no se puede repetir. */
    @Transactional
    public Cargo guardar(Cargo datos) {
        boolean repetido = datos.getId() == null
                ? cargos.existsByNombreIgnoreCase(datos.getNombre())
                : cargos.existsByNombreIgnoreCaseAndIdNot(datos.getNombre(), datos.getId());
        if (repetido)
            throw new ReglaNegocioException("nombre", "Ya existe un cargo con ese nombre");

        if (datos.getId() == null) {
            return cargos.save(new Cargo(datos.getNombre(), datos.getSalario()));
        }
        Cargo bd = buscar(datos.getId());
        bd.setNombre(datos.getNombre());
        bd.setSalario(datos.getSalario());
        return bd;
    }
}
