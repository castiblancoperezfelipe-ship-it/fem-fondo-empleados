package com.rubi.fem.controlador;

import com.rubi.fem.modelo.Firma;
import com.rubi.fem.servicio.CodigoReenviadoException;
import com.rubi.fem.servicio.FirmaServicio;
import com.rubi.fem.servicio.FlujoFirmaServicio;
import com.rubi.fem.servicio.ReglaNegocioException;
import com.rubi.fem.servicio.WhatsAppServicio;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pantalla donde se ingresa el código de 6 dígitos recibido por WhatsApp (RF-15, RF-16)
 * y bandeja de mensajes enviados (evidencia del envío en modo simulado).
 */
@Controller
public class FirmaControlador {

    private final FlujoFirmaServicio flujo;
    private final FirmaServicio firmaServicio;
    private final WhatsAppServicio whatsapp;

    public FirmaControlador(FlujoFirmaServicio flujo, FirmaServicio firmaServicio, WhatsAppServicio whatsapp) {
        this.flujo = flujo;
        this.firmaServicio = firmaServicio;
        this.whatsapp = whatsapp;
    }

    @GetMapping("/firmas/{id}")
    public String ver(@PathVariable Long id, Model model) {
        FlujoFirmaServicio.Vista v = flujo.vista(id);
        model.addAttribute("v", v);
        model.addAttribute("f", v.firma());
        model.addAttribute("minutos", firmaServicio.getMinutosVigencia());
        model.addAttribute("simulado", !whatsapp.isReal());
        model.addAttribute("activo", v.firma().getDocTipo() == Firma.TipoDocumento.PRESTAMO ? "prestamos" : "empleados");
        return "firmas/firmar";
    }

    @PostMapping("/firmas/{id}")
    public String firmar(@PathVariable Long id, @RequestParam(required = false) String codigo,
                         RedirectAttributes flash) {
        try {
            FlujoFirmaServicio.Resultado r = flujo.firmar(id, codigo);
            flash.addFlashAttribute("ok", r.mensaje());
            return "redirect:" + r.volverA();
        } catch (CodigoReenviadoException e) {
            // RN-11: tras 3 intentos fallidos se envió otro código: se pasa a la firma nueva
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/firmas/" + e.getNuevaFirmaId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/firmas/" + id;
        }
    }

    @PostMapping("/firmas/{id}/reenviar")
    public String reenviar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            Firma nueva = flujo.reenviar(id);
            flash.addFlashAttribute("ok", "Se envió un código nuevo al celular " + nueva.getCelularOculto()
                    + ". El código anterior ya no sirve.");
            return "redirect:/firmas/" + nueva.getId();
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/firmas/" + id;
        }
    }

    /** Bandeja de WhatsApp: los últimos mensajes enviados (en modo real se ocultan los códigos). */
    @GetMapping("/whatsapp")
    public String bandeja(Model model) {
        model.addAttribute("mensajes", whatsapp.bandeja());
        model.addAttribute("modo", whatsapp.getModo());
        model.addAttribute("simulado", !whatsapp.isReal());
        model.addAttribute("activo", "whatsapp");
        return "firmas/whatsapp";
    }
}
