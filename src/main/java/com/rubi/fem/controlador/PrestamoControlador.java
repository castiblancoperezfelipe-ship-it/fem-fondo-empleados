package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Empleado;
import com.rubi.fem.modelo.Prestamo;
import com.rubi.fem.modelo.EstadoPrestamo;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.PrestamoRepositorio;
import com.rubi.fem.modelo.Afiliacion;
import com.rubi.fem.modelo.Firma;
import com.rubi.fem.servicio.AfiliacionServicio;
import com.rubi.fem.servicio.PdfPrestamoServicio;
import com.rubi.fem.servicio.PrestamoServicio;
import com.rubi.fem.servicio.TipoPrestamoServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/prestamos")
public class PrestamoControlador {

    private final PrestamoRepositorio prestamos;
    private final EmpleadoRepositorio empleados;
    private final PrestamoServicio servicio;
    private final AfiliacionServicio afiliaciones;
    private final TipoPrestamoServicio tipos;
    private final PdfPrestamoServicio pdf;

    public PrestamoControlador(PrestamoRepositorio prestamos, EmpleadoRepositorio empleados,
                              PrestamoServicio servicio, AfiliacionServicio afiliaciones,
                              TipoPrestamoServicio tipos, PdfPrestamoServicio pdf) {
        this.pdf = pdf;
        this.prestamos = prestamos;
        this.empleados = empleados;
        this.servicio = servicio;
        this.afiliaciones = afiliaciones;
        this.tipos = tipos;
    }

    @ModelAttribute("activo")
    public String menu() { return "prestamos"; }

    @GetMapping
    public String listar(@RequestParam(required = false) EstadoPrestamo estado, Model model) {
        List<Prestamo> todos = prestamos.listarConEmpleado();
        Map<EstadoPrestamo, Long> conteo = new LinkedHashMap<>();
        for (EstadoPrestamo e : EstadoPrestamo.values()) {
            conteo.put(e, todos.stream().filter(c -> c.getEstado() == e).count());
        }
        model.addAttribute("prestamos", estado == null ? todos
                : todos.stream().filter(c -> c.getEstado() == estado).toList());
        model.addAttribute("conteo", conteo);
        model.addAttribute("total", todos.size());
        model.addAttribute("filtro", estado);
        return "prestamos/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(@RequestParam(required = false) Long empleadoId, Model model) {
        // RN-02: solo aparecen empleados activos y afiliados al fondo
        List<Empleado> activos = afiliaciones.afiliadosActivos().stream().map(Afiliacion::getEmpleado).toList();
        // RN-05: cuota máxima que puede pagar cada empleado; el formulario la muestra al elegirlo
        Map<Long, PrestamoServicio.Capacidad> capacidades = new LinkedHashMap<>();
        for (Empleado a : activos) capacidades.put(a.getId(), servicio.capacidad(a.getId()));

        model.addAttribute("empleados", activos);
        model.addAttribute("capacidades", capacidades);
        model.addAttribute("tipos", tipos.listar());
        // Si vuelve de un error, conserva lo que la persona había escrito
        if (!model.containsAttribute("seleccionado")) model.addAttribute("seleccionado", empleadoId);
        return "prestamos/formulario";
    }

    @PostMapping
    public String solicitar(@RequestParam(required = false) Long empleadoId,
                            @RequestParam(required = false) BigDecimal monto,
                            @RequestParam(required = false) Integer plazoMeses,
                            @RequestParam(required = false) Long tipoId,
                            @RequestParam(defaultValue = "false") boolean descuentaNomina,
                            RedirectAttributes flash) {
        try {
            Prestamo c = servicio.solicitar(empleadoId, monto, plazoMeses, tipoId, descuentaNomina);
            flash.addFlashAttribute("ok", "Préstamo #" + c.getId() + " solicitado. Para aprobarlo deben firmar el empleado y el gerente.");
            return "redirect:/prestamos/" + c.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            flash.addFlashAttribute("seleccionado", empleadoId);
            flash.addFlashAttribute("montoPrevio", monto);
            flash.addFlashAttribute("plazoPrevio", plazoMeses);
            flash.addFlashAttribute("tipoPrevio", tipoId);
            flash.addFlashAttribute("nominaPrevia", descuentaNomina);
            return "redirect:/prestamos/nuevo";
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        return conDocumento(id, model, "prestamos/detalle");
    }

    /** RF-17: documento del préstamo (pagaré con el plan de pagos) que se firma con los códigos. */
    @GetMapping("/{id}/documento")
    public String documento(@PathVariable Long id, Model model) {
        return conDocumento(id, model, "prestamos/documento");
    }

    private String conDocumento(Long id, Model model, String vista) {
        Prestamo c = servicio.buscar(id);
        List<Firma> firmas = servicio.firmas(id);
        model.addAttribute("c", c);
        model.addAttribute("hoy", java.time.LocalDate.now());
        model.addAttribute("firmas", firmas);
        model.addAttribute("firmaEmpleado", ultimaFirma(firmas, Firma.Firmante.EMPLEADO));
        model.addAttribute("firmaGerente", ultimaFirma(firmas, Firma.Firmante.GERENTE));
        model.addAttribute("firmadoPorAmbos", servicio.firmadoPorAmbos(id));
        return vista;
    }

    /** La firma que cuenta de cada firmante: la firmada, o si no, la más reciente. */
    private static Firma ultimaFirma(List<Firma> firmas, Firma.Firmante quien) {
        Firma ultima = null;
        for (Firma f : firmas) {
            if (f.getFirmante() != quien) continue;
            if (f.isFirmada()) return f;
            ultima = f;
        }
        return ultima;
    }

    /** RF-18: genera el documento y envía el código al empleado. */
    @PostMapping("/{id}/firmas")
    public String iniciarFirmas(@PathVariable Long id, RedirectAttributes flash) {
        try {
            Firma f = servicio.iniciarFirmas(id);
            flash.addFlashAttribute("ok", "Se envió un código de 6 dígitos por WhatsApp a " + f.getNombreFirmante()
                    + " (celular " + f.getCelularOculto() + ").");
            return "redirect:/firmas/" + f.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/prestamos/" + id;
        }
    }

    /** RF-24: PDF del préstamo con las dos firmas (nombre, fecha y hora, código). */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable Long id) {
        byte[] bytes = pdf.generar(id);     // si faltan firmas lanza ReglaNegocioException (página de error)
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("prestamo-" + id + "-firmado.pdf").build().toString())
                .body(bytes);
    }

    @PostMapping("/{id}/rechazar")
    public String rechazar(@PathVariable Long id, RedirectAttributes flash) {
        return accion(id, flash, () -> servicio.rechazar(id), "Préstamo rechazado");
    }

    /** RF-12: marcar / desmarcar el descuento por nómina. */
    @PostMapping("/{id}/nomina")
    public String nomina(@PathVariable Long id, @RequestParam boolean descuenta, RedirectAttributes flash) {
        return accion(id, flash, () -> servicio.cambiarDescuentoNomina(id, descuenta),
                descuenta ? "El préstamo quedó marcado para descuento por nómina"
                          : "El préstamo ya no se descuenta por nómina");
    }

    private String accion(Long id, RedirectAttributes flash, Runnable operacion, String mensaje) {
        try {
            operacion.run();
            flash.addFlashAttribute("ok", mensaje);
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/prestamos/" + id;
    }

    @PostMapping("/cuotas/{cuotaId}/pagar")
    public String pagarCuota(@PathVariable Long cuotaId, @RequestParam Long prestamoId,
                             RedirectAttributes flash) {
        try {
            Prestamo c = servicio.pagarCuota(cuotaId);
            flash.addFlashAttribute("ok", c.getEstado() == EstadoPrestamo.PAGADO
                    ? "¡Última cuota pagada! El préstamo quedó saldado."
                    : "Cuota pagada. El préstamo está en pago.");
            return "redirect:/prestamos/" + c.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/prestamos/" + prestamoId;
        }
    }
}
