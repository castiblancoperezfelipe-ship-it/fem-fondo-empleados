package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Prestamo;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.EstadoPrestamo;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.modelo.Firma;
import com.rubi.fem.servicio.ActualizacionServicio;
import com.rubi.fem.servicio.CargoServicio;
import com.rubi.fem.servicio.PrestamoServicio;
import com.rubi.fem.servicio.EmpleadoServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

/**
 * Presentación del módulo de empleados. No tiene reglas de negocio:
 * todo lo valida EmpleadoServicio. No existe opción de eliminar (RF-04, RN-10).
 */
@Controller
@RequestMapping("/empleados")
public class EmpleadoControlador {

    private final EmpleadoServicio servicio;
    private final CargoServicio cargos;
    private final ConsultasHibernate consultas;
    private final PrestamoServicio prestamoServicio;
    private final ActualizacionServicio actualizaciones;

    public EmpleadoControlador(EmpleadoServicio servicio, CargoServicio cargos, ConsultasHibernate consultas,
                               PrestamoServicio prestamoServicio, ActualizacionServicio actualizaciones) {
        this.actualizaciones = actualizaciones;
        this.servicio = servicio;
        this.cargos = cargos;
        this.consultas = consultas;
        this.prestamoServicio = prestamoServicio;
    }

    @ModelAttribute("activo")
    public String menu() { return "empleados"; }

    /** Seguridad: el formulario solo puede llenar estos campos (nunca el estado ni las listas). */
    @InitBinder("empleado")
    public void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("id", "documento", "nombres", "apellidos", "celular", "correo",
                "direccion", "fechaNacimiento", "cargo.id", "salario");
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("empleados", servicio.listar(q));
        return "empleados/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("empleado", new Empleado());
        return formulario(model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("empleado", servicio.buscar(id));
        return formulario(model);
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("empleado") Empleado empleado, BindingResult errores,
                          Model model, RedirectAttributes flash) {
        if (errores.hasErrors()) return formulario(model);
        try {
            if (empleado.getId() == null) {
                Empleado nuevo = servicio.registrar(empleado);
                flash.addFlashAttribute("ok", "Empleado registrado: " + nuevo.getNombreCompleto());
                return "redirect:/empleados/" + nuevo.getId();
            }
            // RN-07: el cambio queda pendiente hasta que el empleado lo firme con su código
            Firma f = actualizaciones.solicitar(empleado.getId(), empleado);
            flash.addFlashAttribute("ok", "La actualización quedó pendiente de firma. Se envió un código por WhatsApp a "
                    + f.getNombreFirmante() + " (celular " + f.getCelularOculto() + ").");
            return "redirect:/firmas/" + f.getId();
        } catch (ReglaNegocioException e) {
            // El servicio dice qué campo falló (documento o celular repetido, cargo...)
            if (e.getCampo() != null) errores.rejectValue(e.getCampo(), "regla", e.getMessage());
            else model.addAttribute("errorGeneral", e.getMessage());
            return formulario(model);
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        Empleado a = servicio.buscar(id);
        model.addAttribute("a", a);
        model.addAttribute("totalAhorrado", consultas.totalAhorradoPor(id));
        // RF-07: préstamos vigentes (aprobados) con su cuota y lo que falta por pagar
        List<Prestamo> vigentes = a.getPrestamos().stream()
                .filter(Prestamo::isVigente).toList();
        model.addAttribute("vigentes", vigentes);
        model.addAttribute("cuotaVigente", vigentes.stream().map(Prestamo::getValorCuotaFija)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("deudaVigente", vigentes.stream().map(Prestamo::getSaldoPendiente)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("capacidad", prestamoServicio.capacidad(id));   // RN-05
        model.addAttribute("actualizaciones", actualizaciones.historial(id)); // RF-13
        return "empleados/detalle";
    }

    /** RF-04: borrado lógico. */
    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            flash.addFlashAttribute("ok", servicio.inactivar(id).getNombreCompleto() + " quedó inactivo");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/empleados/" + id;
    }

    @PostMapping("/{id}/reactivar")
    public String reactivar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            flash.addFlashAttribute("ok", servicio.reactivar(id).getNombreCompleto() + " fue reactivado");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/empleados/" + id;
    }

    private String formulario(Model model) {
        model.addAttribute("cargos", cargos.listar());
        return "empleados/formulario";
    }
}
