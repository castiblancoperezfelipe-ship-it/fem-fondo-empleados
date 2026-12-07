package com.rubi.fem.controlador;

import com.rubi.fem.modelo.TipoPrestamo;
import com.rubi.fem.servicio.ReglaNegocioException;
import com.rubi.fem.servicio.TipoPrestamoServicio;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** RF-08: parametrizar los tipos de préstamo (monto máximo, plazo máximo y tasa). */
@Controller
@RequestMapping("/tipos-prestamo")
public class TipoPrestamoControlador {

    private final TipoPrestamoServicio servicio;

    public TipoPrestamoControlador(TipoPrestamoServicio servicio) {
        this.servicio = servicio;
    }

    @ModelAttribute("activo")
    public String menu() { return "prestamos"; }   // se resalta "Préstamos" en el menú

    @InitBinder("tipo")
    public void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("id", "nombre", "montoMax", "plazoMax", "tasa");
    }

    @GetMapping
    public String listar(@RequestParam(required = false) Long editar, Model model) {
        model.addAttribute("tipo", editar == null ? new TipoPrestamo() : servicio.buscar(editar));
        return pagina(model);
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("tipo") TipoPrestamo tipo, BindingResult errores,
                          Model model, RedirectAttributes flash) {
        if (errores.hasErrors()) return pagina(model);
        try {
            boolean nuevo = tipo.getId() == null;
            TipoPrestamo t = servicio.guardar(tipo);
            flash.addFlashAttribute("ok", (nuevo ? "Tipo de préstamo creado: " : "Parámetros actualizados: ") + t.getNombre());
            return "redirect:/tipos-prestamo";
        } catch (ReglaNegocioException e) {
            if (e.getCampo() != null) errores.rejectValue(e.getCampo(), "regla", e.getMessage());
            else errores.reject("regla", e.getMessage());
            return pagina(model);
        }
    }

    private String pagina(Model model) {
        model.addAttribute("tipos", servicio.listar());
        return "tipos-prestamo/lista";
    }
}
