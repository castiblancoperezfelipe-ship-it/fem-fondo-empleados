package com.rubi.fem.controlador;

import com.rubi.fem.servicio.AfiliacionServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;

/** RF-05: afiliar a un empleado al fondo y cambiar su aporte mensual (desde la ficha del empleado). */
@Controller
@RequestMapping("/empleados/{id}")
public class AfiliacionControlador {

    private final AfiliacionServicio servicio;

    public AfiliacionControlador(AfiliacionServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/afiliar")
    public String afiliar(@PathVariable Long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaAfiliacion,
                          @RequestParam(required = false) BigDecimal aporteMensual,
                          RedirectAttributes flash) {
        try {
            servicio.afiliar(id, fechaAfiliacion, aporteMensual);
            flash.addFlashAttribute("ok", "Empleado afiliado al fondo");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/empleados/" + id;
    }

    @PostMapping("/aporte-mensual")
    public String cambiarAporte(@PathVariable Long id,
                                @RequestParam(required = false) BigDecimal aporteMensual,
                                RedirectAttributes flash) {
        try {
            servicio.cambiarAporteMensual(id, aporteMensual);
            flash.addFlashAttribute("ok", "Aporte mensual actualizado");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/empleados/" + id;
    }
}
