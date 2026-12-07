package com.rubi.fem.controlador;

import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.servicio.NominaServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.YearMonth;
import java.util.List;

/** RF-21 y RF-22: generar los descuentos por nómina de un período y ver el reporte. */
@Controller
@RequestMapping("/nomina")
public class NominaControlador {

    private final NominaServicio servicio;
    private final ConsultasHibernate consultas;

    public NominaControlador(NominaServicio servicio, ConsultasHibernate consultas) {
        this.servicio = servicio;
        this.consultas = consultas;
    }

    @ModelAttribute("activo")
    public String menu() { return "nomina"; }

    @GetMapping
    public String ver(@RequestParam(required = false) String periodo, Model model) {
        List<String> periodos = servicio.periodosGenerados();
        // Sin período elegido se muestra el último generado
        String elegido = (periodo == null || periodo.isBlank())
                ? (periodos.isEmpty() ? null : periodos.get(0))
                : NominaServicio.periodo(periodo).toString();
        model.addAttribute("periodos", periodos);
        model.addAttribute("elegido", elegido);
        model.addAttribute("sugerido", YearMonth.now().toString());
        model.addAttribute("mesActual", YearMonth.now().toString());
        if (elegido != null) {
            model.addAttribute("porEmpleado", consultas.descuentosPorEmpleado(elegido));   // RF-22
            model.addAttribute("total", consultas.totalRecaudadoPeriodo(elegido));
            model.addAttribute("detalle", servicio.delPeriodo(elegido));
        }
        return "nomina/nomina";
    }

    @PostMapping("/generar")
    public String generar(@RequestParam(required = false) String periodo, RedirectAttributes flash) {
        try {
            NominaServicio.Generacion g = servicio.generar(periodo);
            String msg = "Nómina de " + g.periodo() + " generada: " + g.descuentos() + " descuentos a "
                    + g.empleados() + " empleados por $" + com.rubi.fem.servicio.PrestamoServicio.pesos(g.total()) + ".";
            if (!g.omitidos().isEmpty()) msg += " No se descontaron: " + String.join("; ", g.omitidos()) + ".";
            flash.addFlashAttribute("ok", msg);
            return "redirect:/nomina?periodo=" + g.periodo();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/nomina";
        }
    }
}
