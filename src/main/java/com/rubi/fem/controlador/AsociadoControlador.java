package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Asociado;
import com.rubi.fem.repositorio.AsociadoRepositorio;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.servicio.CreditoServicio;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/asociados")
public class AsociadoControlador {

    private final AsociadoRepositorio asociados;
    private final ConsultasHibernate consultas;
    private final CreditoServicio creditoServicio;

    public AsociadoControlador(AsociadoRepositorio asociados, ConsultasHibernate consultas,
                               CreditoServicio creditoServicio) {
        this.asociados = asociados;
        this.consultas = consultas;
        this.creditoServicio = creditoServicio;
    }

    @ModelAttribute("activo")
    public String menu() { return "asociados"; }

    /** Seguridad: el formulario solo puede llenar los datos personales, nunca las listas ni el estado. */
    @InitBinder("asociado")
    public void camposPermitidos(WebDataBinder binder) {
        binder.setDisallowedFields("aportes*", "creditos*", "activo");
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("asociados",
                (q == null || q.isBlank()) ? asociados.findAllByOrderByApellidosAsc() : asociados.buscar(q.trim()));
        return "asociados/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("asociado", new Asociado());
        return "asociados/formulario";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("asociado", buscar(id));
        return "asociados/formulario";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("asociado") Asociado asociado, BindingResult errores,
                          RedirectAttributes flash) {
        // Cédula repetida (solo al crear, o si la cambiaron al editar)
        boolean cedulaOcupada = asociados.existsByCedula(asociado.getCedula())
                && (asociado.getId() == null
                    || !buscar(asociado.getId()).getCedula().equals(asociado.getCedula()));
        if (cedulaOcupada) {
            errores.rejectValue("cedula", "duplicada", "Ya existe un asociado con esa cédula");
        }
        if (errores.hasErrors()) {
            return "asociados/formulario";
        }

        if (asociado.getId() == null) {
            asociados.save(asociado);                       // INSERT
            flash.addFlashAttribute("ok", "Asociado registrado: " + asociado.getNombreCompleto());
        } else {
            Asociado bd = buscar(asociado.getId());         // entidad "managed" por Hibernate
            bd.setCedula(asociado.getCedula());
            bd.setNombres(asociado.getNombres());
            bd.setApellidos(asociado.getApellidos());
            bd.setCargo(asociado.getCargo());
            bd.setTienda(asociado.getTienda());
            bd.setCorreo(asociado.getCorreo());
            bd.setSalario(asociado.getSalario());
            bd.setFechaIngreso(asociado.getFechaIngreso());
            asociados.save(bd);                             // UPDATE
            flash.addFlashAttribute("ok", "Datos actualizados");
        }
        return "redirect:/asociados";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        Asociado a = buscar(id);
        model.addAttribute("a", a);
        model.addAttribute("totalAhorrado", consultas.totalAhorradoPor(id));
        model.addAttribute("cupo", creditoServicio.cupoMaximo(id));
        model.addAttribute("cupoDisponible", creditoServicio.cupoDisponible(id));
        return "asociados/detalle";
    }

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, RedirectAttributes flash) {
        Asociado a = buscar(id);
        a.setActivo(!a.isActivo());
        asociados.save(a);
        flash.addFlashAttribute("ok", a.getNombreCompleto() + (a.isActivo() ? " fue activado" : " fue retirado del fondo"));
        return "redirect:/asociados/" + id;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes flash) {
        Asociado a = buscar(id);
        // orphanRemoval/cascade: Hibernate borra también sus aportes, créditos y cuotas
        asociados.delete(a);
        flash.addFlashAttribute("ok", "Se eliminó a " + a.getNombreCompleto() + " y todos sus movimientos");
        return "redirect:/asociados";
    }

    private Asociado buscar(Long id) {
        return asociados.findById(id).orElseThrow(() -> new IllegalArgumentException("El asociado #" + id + " no existe"));
    }
}
