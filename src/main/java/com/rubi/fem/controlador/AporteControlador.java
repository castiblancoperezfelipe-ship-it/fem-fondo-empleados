package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Aporte;
import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.TipoAporte;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/aportes")
public class AporteControlador {

    private final AporteRepositorio aportes;
    private final EmpleadoRepositorio empleados;

    public AporteControlador(AporteRepositorio aportes, EmpleadoRepositorio empleados) {
        this.aportes = aportes;
        this.empleados = empleados;
    }

    @ModelAttribute("activo")
    public String menu() { return "aportes"; }

    /** Lista de aportes. Con ?empleadoId=N filtra el historial y deja a esa persona elegida en el formulario. */
    @GetMapping
    public String listar(@RequestParam(required = false) Long empleadoId, Model model) {
        List<Aporte> lista = aportes.listarConEmpleado();
        if (empleadoId != null) {
            lista = lista.stream().filter(ap -> ap.getEmpleado().getId().equals(empleadoId)).toList();
            empleados.findById(empleadoId).ifPresent(a -> model.addAttribute("filtrado", a));
        }
        model.addAttribute("aportes", lista);
        model.addAttribute("totalLista", lista.stream().map(Aporte::getValor).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("empleados", empleados.findAllByOrderByApellidosAsc()
                .stream().filter(Empleado::isActivo).toList());
        model.addAttribute("tipos", TipoAporte.values());
        model.addAttribute("seleccionado", empleadoId);
        model.addAttribute("hoy", LocalDate.now());
        return "aportes/lista";
    }

    @PostMapping
    public String registrar(@RequestParam(required = false) Long empleadoId,
                            @RequestParam(required = false) BigDecimal valor,
                            @RequestParam(required = false) TipoAporte tipo,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                            @RequestParam(required = false) String volver,
                            RedirectAttributes flash) {
        String destino = "redirect:/aportes" + (empleadoId != null && "filtro".equals(volver) ? "?empleadoId=" + empleadoId : "");
        String error = null;
        Empleado a = null;
        if (empleadoId == null) error = "Selecciona el empleado que hace el aporte";
        else if ((a = empleados.findById(empleadoId).orElse(null)) == null) error = "El empleado no existe";
        else if (!a.isActivo()) error = a.getNombreCompleto() + " está retirado del fondo y no puede registrar aportes";
        else if (tipo == null) error = "Selecciona el tipo de aporte";
        else if (valor == null || valor.signum() <= 0) error = "El valor del aporte debe ser mayor a 0";
        else if (fecha == null) error = "Indica la fecha del aporte";
        else if (fecha.isAfter(LocalDate.now())) error = "La fecha del aporte no puede ser futura";

        if (error != null) {
            flash.addFlashAttribute("error", error);
            return destino;
        }
        aportes.save(new Aporte(a, valor.setScale(0, RoundingMode.HALF_UP), fecha, tipo));
        flash.addFlashAttribute("ok", "Aporte registrado para " + a.getNombreCompleto());
        return destino;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, @RequestParam(required = false) Long empleadoId,
                           RedirectAttributes flash) {
        if (aportes.existsById(id)) {
            aportes.deleteById(id);
            flash.addFlashAttribute("ok", "Aporte eliminado");
        } else {
            flash.addFlashAttribute("error", "Ese aporte ya no existe");
        }
        return "redirect:/aportes" + (empleadoId != null ? "?empleadoId=" + empleadoId : "");
    }
}
