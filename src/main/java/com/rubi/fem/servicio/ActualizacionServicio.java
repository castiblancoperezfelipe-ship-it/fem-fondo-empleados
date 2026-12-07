package com.rubi.fem.servicio;

import com.rubi.fem.modelo.Cargo;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.Firma;
import com.rubi.fem.modelo.SolicitudActualizacion;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.SolicitudActualizacionRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * RF-13 y RN-07: la actualización de datos de un empleado queda "pendiente de firma".
 * Los datos nuevos se guardan en una solicitud; el empleado recibe un código por WhatsApp
 * en su celular ACTUAL y solo cuando lo ingresa bien se copian los datos al empleado.
 */
@Service
public class ActualizacionServicio {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SolicitudActualizacionRepositorio solicitudes;
    private final EmpleadoRepositorio empleados;
    private final EmpleadoServicio empleadoServicio;
    private final FirmaServicio firmaServicio;

    public ActualizacionServicio(SolicitudActualizacionRepositorio solicitudes, EmpleadoRepositorio empleados,
                                 EmpleadoServicio empleadoServicio, FirmaServicio firmaServicio) {
        this.solicitudes = solicitudes;
        this.empleados = empleados;
        this.empleadoServicio = empleadoServicio;
        this.firmaServicio = firmaServicio;
    }

    public static String descripcion(Long solicitudId) {
        return "la actualizacion de datos #" + solicitudId;
    }

    /**
     * Crea la solicitud con los datos nuevos y envía el código al empleado.
     * Devuelve la firma pendiente para mostrar la pantalla donde se ingresa el código.
     */
    @Transactional
    public Firma solicitar(Long empleadoId, Empleado datos) {
        Empleado e = empleados.findById(empleadoId)
                .orElseThrow(() -> new IllegalArgumentException("El empleado #" + empleadoId + " no existe"));
        empleadoServicio.validarUnicos(datos, empleadoId);              // RN-01
        Cargo cargo = empleadoServicio.cargoValido(datos.getCargo());

        String resumen = resumenCambios(e, datos, cargo);
        if (resumen.isEmpty())
            throw new ReglaNegocioException("No cambiaste ningún dato");

        // Solo vale la última solicitud: las pendientes anteriores se cancelan y sus códigos vencen
        for (SolicitudActualizacion vieja : solicitudes.findByEmpleadoIdAndEstado(
                empleadoId, SolicitudActualizacion.Estado.PENDIENTE_FIRMA)) {
            vieja.setEstado(SolicitudActualizacion.Estado.CANCELADA);
            firmaServicio.vencerPendientes(Firma.TipoDocumento.ACTUALIZACION_DATOS, vieja.getId());
        }

        SolicitudActualizacion s = new SolicitudActualizacion();
        s.setEmpleado(e);
        s.setDocumento(datos.getDocumento());
        s.setNombres(datos.getNombres());
        s.setApellidos(datos.getApellidos());
        s.setCelular(datos.getCelular());
        s.setCorreo(vacioANulo(datos.getCorreo()));
        s.setDireccion(vacioANulo(datos.getDireccion()));
        s.setFechaNacimiento(datos.getFechaNacimiento());
        s.setCargo(cargo);
        s.setSalario(datos.getSalario());
        s.setResumenCambios(resumen);
        s.setCreadaEl(LocalDateTime.now());
        solicitudes.save(s);

        // El código va al celular que el empleado tiene registrado HOY (no al nuevo):
        // así confirma el cambio quien es dueño de los datos.
        return firmaServicio.generar(Firma.TipoDocumento.ACTUALIZACION_DATOS, s.getId(), Firma.Firmante.EMPLEADO,
                e.getNombreCompleto(), e.getCelular(), descripcion(s.getId()));
    }

    /**
     * Revisa, ANTES de validar el código, que la solicitud todavía se pueda aplicar.
     * Sin @Transactional a propósito: se ejecuta dentro de la transacción de FlujoFirmaServicio.
     */
    public SolicitudActualizacion validarAplicable(Long solicitudId) {
        SolicitudActualizacion s = buscar(solicitudId);
        if (!s.isPendiente())
            throw new ReglaNegocioException("Esta actualización ya está " + s.getEstado().getEtiqueta().toLowerCase());
        Empleado datos = new Empleado();
        datos.setDocumento(s.getDocumento());
        datos.setCelular(s.getCelular());
        empleadoServicio.validarUnicos(datos, s.getEmpleado().getId());  // otro pudo tomar el dato mientras tanto
        return s;
    }

    /** RN-07: solo se llama cuando el código ya se validó. */
    public void aplicar(SolicitudActualizacion s) {
        s.aplicarA(s.getEmpleado());
        s.setEstado(SolicitudActualizacion.Estado.APLICADA);
        s.setAplicadaEl(LocalDateTime.now());
    }

    public SolicitudActualizacion buscar(Long id) {
        return solicitudes.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("La actualización #" + id + " no existe"));
    }

    @Transactional(readOnly = true)
    public List<SolicitudActualizacion> historial(Long empleadoId) {
        return solicitudes.findByEmpleadoIdOrderByCreadaElDesc(empleadoId);
    }

    /** Texto con cada dato que cambia: "Celular: 3101110001 → 3209998877". */
    private static String resumenCambios(Empleado actual, Empleado nuevo, Cargo cargo) {
        List<String> cambios = new ArrayList<>();
        comparar(cambios, "Documento", actual.getDocumento(), nuevo.getDocumento());
        comparar(cambios, "Nombres", actual.getNombres(), nuevo.getNombres());
        comparar(cambios, "Apellidos", actual.getApellidos(), nuevo.getApellidos());
        comparar(cambios, "Celular", actual.getCelular(), nuevo.getCelular());
        comparar(cambios, "Correo", vacioANulo(actual.getCorreo()), vacioANulo(nuevo.getCorreo()));
        comparar(cambios, "Dirección", vacioANulo(actual.getDireccion()), vacioANulo(nuevo.getDireccion()));
        comparar(cambios, "Fecha de nacimiento", fecha(actual.getFechaNacimiento()), fecha(nuevo.getFechaNacimiento()));
        comparar(cambios, "Cargo", actual.getCargo().getNombre(), cargo.getNombre());
        if (nuevo.getSalario() == null || actual.getSalario().compareTo(nuevo.getSalario()) != 0)
            cambios.add("Salario: $" + pesos(actual.getSalario()) + " → $" + pesos(nuevo.getSalario()));
        return String.join("\n", cambios);
    }

    private static void comparar(List<String> cambios, String campo, String antes, String despues) {
        if (!Objects.equals(antes, despues))
            cambios.add(campo + ": " + (antes == null ? "(vacío)" : antes) + " → " + (despues == null ? "(vacío)" : despues));
    }

    private static String fecha(LocalDate f) { return f == null ? null : f.format(FECHA); }

    private static String pesos(BigDecimal v) { return v == null ? "—" : PrestamoServicio.pesos(v); }

    private static String vacioANulo(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
