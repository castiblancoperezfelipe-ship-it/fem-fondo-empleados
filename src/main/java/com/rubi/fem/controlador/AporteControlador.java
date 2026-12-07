package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Aporte;
import com.rubi.fem.modelo.Asociado;
import com.rubi.fem.modelo.TipoAporte;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.AsociadoRepositorio;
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
    private final AsociadoRepositorio asociados;

    public AporteControlador(AporteRepositorio aportes, AsociadoRepositorio asociados) {
        this.aportes = aportes;
        this.asociados = asociados;
    }

    @ModelAttribute("activo")
    public String menu() { return "aportes"; }

    /** Lista de aportes. Con ?asociadoId=N filtra el historial y deja a esa persona elegida en el formulario. */
    @GetMapping
    public String listar(@RequestParam(required = false) Long asociadoId, Model model) {
        List<Aporte> lista = aportes.listarConAsociado();
        if (asociadoId != null) {
            lista = lista.stream().filter(ap -> ap.getAsociado().getId().equals(asociadoId)).toList();
            asociados.findById(asociadoId).ifPresent(a -> model.addAttribute("filtrado", a));
        }
        model.addAttribute("aportes", lista);
        model.addAttribute("totalLista", lista.stream().map(Aporte::getValor).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("asociados", asociados.findAllByOrderByApellidosAsc()
                .stream().filter(Asociado::isActivo).toList());
        model.addAttribute("tipos", TipoAporte.values());
        model.addAttribute("seleccionado", asociadoId);
        model.addAttribute("hoy", LocalDate.now());
        return "aportes/lista";
    }

    @PostMapping
    public String registrar(@RequestParam(required = false) Long asociadoId,
                            @RequestParam(required = false) BigDecimal valor,
                            @RequestParam(required = false) TipoAporte tipo,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                            @RequestParam(required = false) String volver,
                            RedirectAttributes flash) {
        String destino = "redirect:/aportes" + (asociadoId != null && "filtro".equals(volver) ? "?asociadoId=" + asociadoId : "");
        String error = null;
        Asociado a = null;
        if (asociadoId == null) error = "Selecciona el asociado que hace el aporte";
        else if ((a = asociados.findById(asociadoId).orElse(null)) == null) error = "El asociado no existe";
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
    public String eliminar(@PathVariable Long id, @RequestParam(required = false) Long asociadoId,
                           RedirectAttributes flash) {
        if (aportes.existsById(id)) {
            aportes.deleteById(id);
            flash.addFlashAttribute("ok", "Aporte eliminado");
        } else {
            flash.addFlashAttribute("error", "Ese aporte ya no existe");
        }
        return "redirect:/aportes" + (asociadoId != null ? "?asociadoId=" + asociadoId : "");
    }
}
