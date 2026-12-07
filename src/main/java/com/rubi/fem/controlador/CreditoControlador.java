package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.Credito;
import com.rubi.fem.modelo.EstadoCredito;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.CreditoRepositorio;
import com.rubi.fem.modelo.Afiliacion;
import com.rubi.fem.servicio.AfiliacionServicio;
import com.rubi.fem.servicio.CreditoServicio;
import com.rubi.fem.servicio.TipoPrestamoServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/creditos")
public class CreditoControlador {

    private final CreditoRepositorio creditos;
    private final EmpleadoRepositorio empleados;
    private final CreditoServicio servicio;
    private final AfiliacionServicio afiliaciones;
    private final TipoPrestamoServicio tipos;

    public CreditoControlador(CreditoRepositorio creditos, EmpleadoRepositorio empleados,
                              CreditoServicio servicio, AfiliacionServicio afiliaciones,
                              TipoPrestamoServicio tipos) {
        this.creditos = creditos;
        this.empleados = empleados;
        this.servicio = servicio;
        this.afiliaciones = afiliaciones;
        this.tipos = tipos;
    }

    @ModelAttribute("activo")
    public String menu() { return "creditos"; }

    @GetMapping
    public String listar(@RequestParam(required = false) EstadoCredito estado, Model model) {
        List<Credito> todos = creditos.listarConEmpleado();
        Map<EstadoCredito, Long> conteo = new LinkedHashMap<>();
        for (EstadoCredito e : EstadoCredito.values()) {
            conteo.put(e, todos.stream().filter(c -> c.getEstado() == e).count());
        }
        model.addAttribute("creditos", estado == null ? todos
                : todos.stream().filter(c -> c.getEstado() == estado).toList());
        model.addAttribute("conteo", conteo);
        model.addAttribute("total", todos.size());
        model.addAttribute("filtro", estado);
        return "creditos/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(@RequestParam(required = false) Long empleadoId, Model model) {
        // RN-02: solo aparecen empleados activos y afiliados al fondo
        List<Empleado> activos = afiliaciones.afiliadosActivos().stream().map(Afiliacion::getEmpleado).toList();
        // Cupo disponible de cada empleado: el formulario lo muestra al elegirlo, sin recargar la página
        Map<Long, BigDecimal> cupos = new LinkedHashMap<>();
        for (Empleado a : activos) cupos.put(a.getId(), servicio.cupoDisponible(a.getId()));

        model.addAttribute("empleados", activos);
        model.addAttribute("cupos", cupos);
        model.addAttribute("tipos", tipos.listar());
        // Si vuelve de un error, conserva lo que la persona había escrito
        if (!model.containsAttribute("seleccionado")) model.addAttribute("seleccionado", empleadoId);
        return "creditos/formulario";
    }

    @PostMapping
    public String solicitar(@RequestParam(required = false) Long empleadoId,
                            @RequestParam(required = false) BigDecimal monto,
                            @RequestParam(required = false) Integer plazoMeses,
                            @RequestParam(required = false) Long tipoId,
                            RedirectAttributes flash) {
        try {
            Credito c = servicio.solicitar(empleadoId, monto, plazoMeses, tipoId);
            flash.addFlashAttribute("ok", "Crédito #" + c.getId() + " solicitado. Queda pendiente de aprobación.");
            return "redirect:/creditos/" + c.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            flash.addFlashAttribute("seleccionado", empleadoId);
            flash.addFlashAttribute("montoPrevio", monto);
            flash.addFlashAttribute("plazoPrevio", plazoMeses);
            flash.addFlashAttribute("tipoPrevio", tipoId);
            return "redirect:/creditos/nuevo";
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("c", creditos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El crédito #" + id + " no existe")));
        model.addAttribute("hoy", java.time.LocalDate.now());
        return "creditos/detalle";
    }

    @PostMapping("/{id}/aprobar")
    public String aprobar(@PathVariable Long id, RedirectAttributes flash) {
        return cambiar(id, EstadoCredito.APROBADO, "Crédito aprobado. Ya se pueden pagar sus cuotas.", flash);
    }

    @PostMapping("/{id}/rechazar")
    public String rechazar(@PathVariable Long id, RedirectAttributes flash) {
        return cambiar(id, EstadoCredito.RECHAZADO, "Crédito rechazado", flash);
    }

    private String cambiar(Long id, EstadoCredito estado, String mensaje, RedirectAttributes flash) {
        try {
            servicio.cambiarEstado(id, estado);
            flash.addFlashAttribute("ok", mensaje);
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/creditos/" + id;
    }

    @PostMapping("/cuotas/{cuotaId}/pagar")
    public String pagarCuota(@PathVariable Long cuotaId, @RequestParam Long creditoId,
                             RedirectAttributes flash) {
        try {
            Credito c = servicio.pagarCuota(cuotaId);
            flash.addFlashAttribute("ok", c.getEstado() == EstadoCredito.PAGADO
                    ? "¡Última cuota pagada! El crédito quedó saldado."
                    : "Cuota pagada");
            return "redirect:/creditos/" + c.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/creditos/" + creditoId;
        }
    }
}
