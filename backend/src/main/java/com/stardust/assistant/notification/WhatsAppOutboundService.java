package com.stardust.assistant.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
@Slf4j
public class WhatsAppOutboundService {

    private final OkHttpClient httpClient = new OkHttpClient();

    @Value("${app.whatsapp-bridge.url:http://localhost:3000}")
    private String bridgeUrl;

    @Value("${app.whatsapp-bridge.send-secret:}")
    private String sendSecret;

    @Value("${app.outbound.manual-only:true}")
    private boolean manualOnly;

    /** @deprecated Automatic sends are blocked when manual-only is enabled. Use {@link #sendMessageManual}. */
    public boolean sendMessage(String phone, String text) {
        if (manualOnly) {
            log.warn("BLOCKED automatic WhatsApp send to {} — manual-only mode is enabled", phone);
            return false;
        }
        return doSend(phone, text);
    }

    /** Explicit user-initiated send only. */
    public boolean sendMessageManual(String phone, String text) {
        return doSend(phone, text);
    }

    private boolean doSend(String phone, String text) {
        if (phone == null || phone.isBlank() || text == null || text.isBlank()) {
            return false;
        }

        try {
            String json = String.format("{\"phone\":\"%s\",\"text\":%s}",
                escapeJson(phone),
                escapeJson(text));

            Request.Builder builder = new Request.Builder()
                .url(bridgeUrl + "/send")
                .post(RequestBody.create(json, MediaType.get("application/json")));

            if (sendSecret != null && !sendSecret.isBlank()) {
                builder.addHeader("X-Bridge-Secret", sendSecret);
            }

            try (Response response = httpClient.newCall(builder.build()).execute()) {
                if (!response.isSuccessful()) {
                    log.warn("WhatsApp bridge send failed: HTTP {}", response.code());
                    return false;
                }
                log.info("WhatsApp message sent to {}", phone);
                return true;
            }
        } catch (IOException e) {
            log.error("WhatsApp bridge send error: {}", e.getMessage());
            return false;
        }
    }

    public boolean isBridgeReachable() {
        try {
            Request request = new Request.Builder()
                .url(bridgeUrl + "/status")
                .get()
                .build();
            try (Response response = httpClient.newCall(request).execute()) {
                return response.isSuccessful();
            }
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isBridgeConnected() {
        try {
            Request request = new Request.Builder()
                .url(bridgeUrl + "/status")
                .get()
                .build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) return false;
                String body = response.body().string();
                return body.contains("\"connected\":true");
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static String escapeJson(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }
}
