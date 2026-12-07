package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Afiliacion;
import com.rubi.fem.modelo.Aporte;
import com.rubi.fem.modelo.TipoAporte;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.servicio.AfiliacionServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RF-06: registrar aportes. Las reglas (afiliado, activo, fecha, valor) y la suma
 * al saldo de ahorro están en AfiliacionServicio. Los aportes no se eliminan:
 * son el historial del fondo y ya están sumados al saldo.
 */
@Controller
@RequestMapping("/aportes")
public class AporteControlador {

    private final AporteRepositorio aportes;
    private final EmpleadoRepositorio empleados;
    private final AfiliacionServicio afiliaciones;

    public AporteControlador(AporteRepositorio aportes, EmpleadoRepositorio empleados,
                             AfiliacionServicio afiliaciones) {
        this.aportes = aportes;
        this.empleados = empleados;
        this.afiliaciones = afiliaciones;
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
        List<Afiliacion> afiliados = afiliaciones.afiliadosActivos();
        // Aporte mensual de cada afiliado: el formulario lo propone al elegirlo
        Map<Long, BigDecimal> sugeridos = new LinkedHashMap<>();
        for (Afiliacion af : afiliados) sugeridos.put(af.getEmpleado().getId(), af.getAporteMensual());

        model.addAttribute("aportes", lista);
        model.addAttribute("totalLista", lista.stream().map(Aporte::getValor).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("afiliados", afiliados);
        model.addAttribute("sugeridos", sugeridos);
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
        try {
            Aporte ap = afiliaciones.registrarAporte(empleadoId, valor, tipo, fecha);
            flash.addFlashAttribute("ok", "Aporte registrado para " + ap.getEmpleado().getNombreCompleto()
                    + ". Su saldo de ahorro se actualizó.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return destino;
    }
}
