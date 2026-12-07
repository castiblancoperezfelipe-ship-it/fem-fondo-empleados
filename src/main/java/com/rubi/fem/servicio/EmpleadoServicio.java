package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Cargo;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.repositorio.CargoRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reglas del módulo de empleados (RF-01 a RF-04, RN-01).
 * Las validaciones están aquí y no en el controlador: así se cumplen
 * aunque el dato llegue por otra vía.
 */
@Service
public class EmpleadoServicio {

    private final EmpleadoRepositorio empleados;
    private final CargoRepositorio cargos;

    public EmpleadoServicio(EmpleadoRepositorio empleados, CargoRepositorio cargos) {
        this.empleados = empleados;
        this.cargos = cargos;
    }

    /** RF-03: lista completa o búsqueda por documento / apellido. */
    @Transactional(readOnly = true)
    public List<Empleado> listar(String texto) {
        return (texto == null || texto.isBlank())
                ? empleados.findAllByOrderByApellidosAsc()
                : empleados.buscar(texto.trim());
    }

    @Transactional(readOnly = true)
    public Empleado buscar(Long id) {
        return empleados.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El empleado #" + id + " no existe"));
    }

    /** RF-01 y RF-02: registra un empleado nuevo con su cargo y salario. */
    @Transactional
    public Empleado registrar(Empleado datos) {
        validarUnicos(datos, null);
        Empleado nuevo = new Empleado(datos.getDocumento(), datos.getNombres(), datos.getApellidos(),
                datos.getCelular(), datos.getCorreo(), datos.getDireccion(), datos.getFechaNacimiento(),
                cargoValido(datos.getCargo()), datos.getSalario());
        return empleados.save(nuevo);                       // INSERT
    }

    /*
     * Editar los datos de un empleado YA NO se hace aquí: el cambio queda pendiente de
     * firma y solo se aplica cuando el empleado lo firma con su código (RN-07).
     * Ver ActualizacionServicio.
     */

    /** RF-04: borrado lógico. El empleado queda en la base con activo = false. */
    @Transactional
    public Empleado inactivar(Long id) {
        Empleado e = buscar(id);
        if (!e.isActivo()) throw new ReglaNegocioException(e.getNombreCompleto() + " ya está inactivo");
        e.setActivo(false);
        return e;
    }

    @Transactional
    public Empleado reactivar(Long id) {
        Empleado e = buscar(id);
        if (e.isActivo()) throw new ReglaNegocioException(e.getNombreCompleto() + " ya está activo");
        e.setActivo(true);
        return e;
    }

    /** RN-01: el documento y el celular no pueden repetirse entre empleados. */
    public void validarUnicos(Empleado datos, Long idActual) {
        boolean documentoOcupado = idActual == null
                ? empleados.existsByDocumento(datos.getDocumento())
                : empleados.existsByDocumentoAndIdNot(datos.getDocumento(), idActual);
        if (documentoOcupado)
            throw new ReglaNegocioException("documento", "Ya existe un empleado con ese documento");

        boolean celularOcupado = idActual == null
                ? empleados.existsByCelular(datos.getCelular())
                : empleados.existsByCelularAndIdNot(datos.getCelular(), idActual);
        if (celularOcupado)
            throw new ReglaNegocioException("celular", "Ese celular ya está registrado a otro empleado");
    }

    public Cargo cargoValido(Cargo cargo) {
        if (cargo == null || cargo.getId() == null)
            throw new ReglaNegocioException("cargo", "Selecciona el cargo");
        return cargos.findById(cargo.getId())
                .orElseThrow(() -> new ReglaNegocioException("cargo", "El cargo seleccionado no existe"));
    }
}
