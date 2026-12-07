package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Cargo;
import com.rubi.fem.servicio.CargoServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** RF-02: lista de cargos con un formulario para crear o editar. */
@Controller
@RequestMapping("/cargos")
public class CargoControlador {

    private final CargoServicio servicio;

    public CargoControlador(CargoServicio servicio) {
        this.servicio = servicio;
    }

    @ModelAttribute("activo")
    public String menu() { return "empleados"; }   // se resalta "Empleados" en el menú

    @InitBinder("cargo")
    public void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("id", "nombre", "salario");
    }

    /** Con ?editar=N el formulario carga ese cargo; si no, sirve para crear uno nuevo. */
    @GetMapping
    public String listar(@RequestParam(required = false) Long editar, Model model) {
        model.addAttribute("cargo", editar == null ? new Cargo() : servicio.buscar(editar));
        return pagina(model);
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("cargo") Cargo cargo, BindingResult errores,
                          Model model, RedirectAttributes flash) {
        if (errores.hasErrors()) return pagina(model);
        try {
            boolean nuevo = cargo.getId() == null;
            Cargo guardado = servicio.guardar(cargo);
            flash.addFlashAttribute("ok", (nuevo ? "Cargo creado: " : "Cargo actualizado: ") + guardado.getNombre());
            return "redirect:/cargos";
        } catch (ReglaNegocioException e) {
            if (e.getCampo() != null) errores.rejectValue(e.getCampo(), "regla", e.getMessage());
            else errores.reject("regla", e.getMessage());
            return pagina(model);
        }
    }

    private String pagina(Model model) {
        model.addAttribute("cargos", servicio.listar());
        model.addAttribute("conteo", servicio.empleadosPorCargo());
        return "cargos/lista";
    }
}
