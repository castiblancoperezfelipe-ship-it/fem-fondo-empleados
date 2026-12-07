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
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * Envío de mensajes por WhatsApp (RF-14, RF-18, RF-19).
 *
 * Tres modos (propiedad fem.whatsapp.modo, variable WHATSAPP_MODO):
 *  - "simulado" (por defecto): el mensaje se escribe en el log y en la bandeja /whatsapp.
 *    El taller lo permite: lo que se evalúa es el flujo del código, no el proveedor.
 *  - "twilio": se envía de verdad con Twilio (sandbox de WhatsApp). Credenciales en
 *    TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN y TWILIO_FROM.
 *  - "callmebot": se envía de verdad con la API gratuita de CallMeBot (CALLMEBOT_APIKEY).
 *
 * Las credenciales se leen de variables de entorno o de secretos.properties: nunca van en el código.
 */
@Service
public class WhatsAppServicio {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppServicio.class);
    private static final int MAX_BANDEJA = 50;

    /** Un mensaje enviado, para la bandeja de evidencia. */
    public record Mensaje(LocalDateTime fechaHora, String celular, String texto, String modo, boolean enviado,
                          String detalle) { }

    private final String modo;
    private final String indicativo;
    private final String callMeBotApiKey;
    private final String twilioSid;
    private final String twilioToken;
    private final String twilioFrom;
    private final String twilioUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final LinkedList<Mensaje> bandeja = new LinkedList<>();

    public WhatsAppServicio(@Value("${fem.whatsapp.modo:simulado}") String modo,
                            @Value("${fem.whatsapp.indicativo:57}") String indicativo,
                            @Value("${fem.whatsapp.callmebot.apikey:}") String callMeBotApiKey,
                            @Value("${fem.whatsapp.twilio.account-sid:}") String twilioSid,
                            @Value("${fem.whatsapp.twilio.auth-token:}") String twilioToken,
                            @Value("${fem.whatsapp.twilio.from:whatsapp:+14155238886}") String twilioFrom,
                            @Value("${fem.whatsapp.twilio.url:https://api.twilio.com}") String twilioUrl) {
        this.modo = modo == null || modo.isBlank() ? "simulado" : modo.trim().toLowerCase();
        this.indicativo = indicativo;
        this.callMeBotApiKey = limpio(callMeBotApiKey);
        this.twilioSid = limpio(twilioSid);
        this.twilioToken = limpio(twilioToken);
        this.twilioFrom = limpio(twilioFrom);
        this.twilioUrl = limpio(twilioUrl).replaceAll("/+$", "");

        if ("callmebot".equals(this.modo) && this.callMeBotApiKey.isEmpty())
            log.warn("WHATSAPP_MODO=callmebot pero falta CALLMEBOT_APIKEY: los mensajes no se podrán enviar");
        if ("twilio".equals(this.modo) && (this.twilioSid.isEmpty() || this.twilioToken.isEmpty()))
            log.warn("WHATSAPP_MODO=twilio pero faltan TWILIO_ACCOUNT_SID o TWILIO_AUTH_TOKEN: los mensajes no se podrán enviar");
        if (!List.of("simulado", "twilio", "callmebot").contains(this.modo))
            log.warn("Modo de WhatsApp desconocido '{}': se usará el envío simulado", this.modo);
        log.info("Envío por WhatsApp en modo: {}", this.modo);
    }

    /** true si los mensajes salen de verdad (Twilio o CallMeBot). */
    public boolean isReal() { return "twilio".equals(modo) || "callmebot".equals(modo); }

    public String getModo() { return modo; }

    /**
     * Envía el mensaje. Nunca lanza excepción: si el envío real falla, queda registrado
     * en el log y en la bandeja, y devuelve false.
     */
    public boolean enviar(String celular, String texto) {
        log.info("[WhatsApp {}] para {}: {}", modo, celular, texto);
        boolean ok = true;
        String detalle = "Simulado: el código se muestra en el log y en esta bandeja";
        if ("twilio".equals(modo)) {
            String error = enviarTwilio(celular, texto);
            ok = error == null;
            detalle = ok ? "Enviado con Twilio" : "Falló el envío con Twilio: " + error;
        } else if ("callmebot".equals(modo)) {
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

    /** Número en formato internacional: 3101110001 -> +573101110001. */
    private String internacional(String celular) {
        String n = celular == null ? "" : celular.replaceAll("[^0-9]", "");
        return "+" + (n.startsWith(indicativo) && n.length() > 10 ? n : indicativo + n);
    }

    /**
     * Twilio: POST {url}/2010-04-01/Accounts/{SID}/Messages.json con autenticación básica
     * (SID:token) y los campos From, To y Body. Devuelve null si salió bien o el error.
     */
    private String enviarTwilio(String celular, String texto) {
        if (twilioSid.isEmpty() || twilioToken.isEmpty()) return "faltan TWILIO_ACCOUNT_SID o TWILIO_AUTH_TOKEN";
        try {
            String from = twilioFrom.startsWith("whatsapp:") ? twilioFrom : "whatsapp:" + twilioFrom;
            String cuerpo = "From=" + URLEncoder.encode(from, StandardCharsets.UTF_8)
                    + "&To=" + URLEncoder.encode("whatsapp:" + internacional(celular), StandardCharsets.UTF_8)
                    + "&Body=" + URLEncoder.encode(texto, StandardCharsets.UTF_8);
            String credenciales = Base64.getEncoder()
                    .encodeToString((twilioSid + ":" + twilioToken).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(URI.create(twilioUrl + "/2010-04-01/Accounts/"
                            + URLEncoder.encode(twilioSid, StandardCharsets.UTF_8) + "/Messages.json"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Basic " + credenciales)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) {
                log.warn("Twilio respondió {}: {}", resp.statusCode(), resp.body());
                String msg = resp.body() == null ? "" : resp.body().replaceAll("(?s).*\"message\"\\s*:\\s*\"([^\"]*)\".*", "$1");
                return "HTTP " + resp.statusCode() + (msg.length() < 300 ? " - " + msg : "");
            }
            return null;
        } catch (Exception e) {
            log.warn("No se pudo enviar el WhatsApp con Twilio: {}", e.getMessage());
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return e.getClass().getSimpleName();
        }
    }

    private boolean enviarCallMeBot(String celular, String texto) {
        if (callMeBotApiKey.isEmpty()) return false;
        try {
            // Los parámetros se codifican (URLEncoder): nunca se pega texto sin escapar en la URL
            String url = "https://api.callmebot.com/whatsapp.php"
                    + "?phone=" + URLEncoder.encode(internacional(celular), StandardCharsets.UTF_8)
                    + "&text=" + URLEncoder.encode(texto, StandardCharsets.UTF_8)
                    + "&apikey=" + URLEncoder.encode(callMeBotApiKey, StandardCharsets.UTF_8);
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

    private static String limpio(String s) { return s == null ? "" : s.trim(); }
}
