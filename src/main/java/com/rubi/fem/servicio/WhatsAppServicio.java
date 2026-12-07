package com.rubi.fem.servicio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * Envío de mensajes por WhatsApp (RF-14, RF-18, RF-19).
 *
 * Dos modos (propiedad fem.whatsapp.modo):
 *  - "simulado" (por defecto): el mensaje se escribe en el log y en la bandeja /whatsapp.
 *    El taller lo permite: lo que se evalúa es el flujo del código, no el proveedor.
 *  - "callmebot": además se envía de verdad con la API gratuita de CallMeBot.
 *    La clave (CALLMEBOT_APIKEY) se lee de una variable de entorno o de secretos.properties.
 */
@Service
public class WhatsAppServicio {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppServicio.class);
    private static final int MAX_BANDEJA = 50;

    /** Un mensaje enviado, para la bandeja de evidencia. */
    public record Mensaje(LocalDateTime fechaHora, String celular, String texto, String modo, boolean enviado,
                          String detalle) { }

    private final String modo;
    private final String apiKey;
    private final String indicativo;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final LinkedList<Mensaje> bandeja = new LinkedList<>();

    public WhatsAppServicio(@Value("${fem.whatsapp.modo:simulado}") String modo,
                            @Value("${fem.whatsapp.callmebot.apikey:}") String apiKey,
                            @Value("${fem.whatsapp.indicativo:57}") String indicativo) {
        this.modo = modo == null ? "simulado" : modo.trim().toLowerCase();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.indicativo = indicativo;
        if (isReal() && this.apiKey.isEmpty())
            log.warn("fem.whatsapp.modo=callmebot pero no hay CALLMEBOT_APIKEY: los mensajes no se podrán enviar");
        log.info("Envío por WhatsApp en modo: {}", this.modo);
    }

    public boolean isReal() { return "callmebot".equals(modo); }

    public String getModo() { return modo; }

    /**
     * Envía el mensaje. Nunca lanza excepción: si el envío real falla, queda registrado
     * en el log y en la bandeja, y devuelve false.
     */
    public boolean enviar(String celular, String texto) {
        log.info("[WhatsApp {}] para {}: {}", modo, celular, texto);
        boolean ok = true;
        String detalle = "Simulado: el código se muestra en el log y en esta bandeja";
        if (isReal()) {
            ok = enviarCallMeBot(celular, texto);
            detalle = ok ? "Enviado con CallMeBot" : "Falló el envío con CallMeBot (ver el log)";
        }
        // En modo real la bandeja no muestra el código: solo que se envió
        String visible = isReal() ? texto.replaceAll("\\d{6}", "******") : texto;
        synchronized (bandeja) {
            bandeja.addFirst(new Mensaje(LocalDateTime.now(), celular, visible, modo, ok, detalle));
            while (bandeja.size() > MAX_BANDEJA) bandeja.removeLast();
        }
        return ok;
    }

    public List<Mensaje> bandeja() {
        synchronized (bandeja) {
            return Collections.unmodifiableList(new ArrayList<>(bandeja));
        }
    }

    private boolean enviarCallMeBot(String celular, String texto) {
        if (apiKey.isEmpty()) return false;
        try {
            // Los parámetros se codifican (URLEncoder): nunca se pega texto sin escapar en la URL
            String url = "https://api.callmebot.com/whatsapp.php"
                    + "?phone=" + URLEncoder.encode(indicativo + celular, StandardCharsets.UTF_8)
                    + "&text=" + URLEncoder.encode(texto, StandardCharsets.UTF_8)
                    + "&apikey=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) {
                log.warn("CallMeBot respondió {}: {}", resp.statusCode(), resp.body());
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("No se pudo enviar el WhatsApp con CallMeBot: {}", e.getMessage());
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return false;
        }
    }
}
