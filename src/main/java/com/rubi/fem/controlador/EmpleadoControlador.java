package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Credito;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.EstadoCredito;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.servicio.CargoServicio;
import com.rubi.fem.servicio.CreditoServicio;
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
    private final CreditoServicio creditoServicio;

    public EmpleadoControlador(EmpleadoServicio servicio, CargoServicio cargos,
                               ConsultasHibernate consultas, CreditoServicio creditoServicio) {
        this.servicio = servicio;
        this.cargos = cargos;
        this.consultas = consultas;
        this.creditoServicio = creditoServicio;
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
            servicio.actualizar(empleado.getId(), empleado);
            flash.addFlashAttribute("ok", "Datos actualizados");
            return "redirect:/empleados/" + empleado.getId();
        } catch (ReglaNegocioException e) {
            // El servicio dice qué campo falló (documento o celular repetido, cargo...)
            if (e.getCampo() != null) errores.rejectValue(e.getCampo(), "regla", e.getMessage());
            else errores.reject("regla", e.getMessage());
            return formulario(model);
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        Empleado a = servicio.buscar(id);
        model.addAttribute("a", a);
        model.addAttribute("totalAhorrado", consultas.totalAhorradoPor(id));
        // RF-07: préstamos vigentes (aprobados) con su cuota y lo que falta por pagar
        List<Credito> vigentes = a.getCreditos().stream()
                .filter(c -> c.getEstado() == EstadoCredito.APROBADO).toList();
        model.addAttribute("vigentes", vigentes);
        model.addAttribute("cuotaVigente", vigentes.stream().map(Credito::getValorCuotaFija)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("deudaVigente", vigentes.stream().map(Credito::getSaldoPendiente)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("cupo", creditoServicio.cupoMaximo(id));
        model.addAttribute("cupoDisponible", creditoServicio.cupoDisponible(id));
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
