package com.stardust.assistant.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class WhatsAppOutboundService {

    private OkHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.whatsapp-bridge.url:http://localhost:3000}")
    private String bridgeUrl;

    @Value("${app.whatsapp-bridge.send-secret:}")
    private String sendSecret;

    @Value("${app.whatsapp-bridge.sync-timeout-seconds:300}")
    private int syncTimeoutSeconds;

    @Value("${app.whatsapp-bridge.sync-poll-interval-ms:2000}")
    private long syncPollIntervalMs;

    @Value("${app.outbound.manual-only:true}")
    private boolean manualOnly;

    @PostConstruct
    void initHttpClients() {
        httpClient = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build();
    }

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

    public record SyncResult(boolean success, int messagesSynced, int trackedIds, String error) {}

    /** Triggers the WhatsApp bridge to pull recent chats and forward to Spring Boot. */
    public SyncResult syncMessages(boolean force) {
        try {
            SyncStartResult start = startAsyncSync(force);
            if (!start.success()) {
                return new SyncResult(false, 0, 0, start.error());
            }
            if (start.alreadySyncing()) {
                log.info("WhatsApp bridge sync already in progress — waiting for completion");
            } else {
                log.info("WhatsApp bridge sync started (force={})", force);
            }
            return waitForSyncCompletion();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SyncResult(false, 0, 0, "WhatsApp sync interrupted");
        } catch (IOException e) {
            log.error("WhatsApp bridge sync error: {}", e.getMessage());
            return new SyncResult(false, 0, 0, e.getMessage());
        }
    }

    private record SyncStartResult(boolean success, boolean alreadySyncing, String error) {}

    private SyncStartResult startAsyncSync(boolean force) throws IOException {
        HttpUrl url = HttpUrl.parse(bridgeUrl + "/sync").newBuilder()
            .addQueryParameter("force", force ? "1" : "0")
            .addQueryParameter("async", "1")
            .build();

        Request.Builder builder = new Request.Builder().url(url).get();
        if (sendSecret != null && !sendSecret.isBlank()) {
            builder.addHeader("X-Bridge-Secret", sendSecret);
        }

        try (Response response = httpClient.newCall(builder.build()).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                return new SyncStartResult(false, false, parseError(body, "HTTP " + response.code()));
            }
            JsonNode json = objectMapper.readTree(body);
            boolean alreadySyncing = json.path("alreadySyncing").asBoolean(false);
            return new SyncStartResult(true, alreadySyncing, null);
        }
    }

    private SyncResult waitForSyncCompletion() throws IOException, InterruptedException {
        Thread.sleep(syncPollIntervalMs);
        long deadline = System.currentTimeMillis() + (syncTimeoutSeconds * 1000L);
        while (System.currentTimeMillis() < deadline) {
            BridgeStatus status = fetchBridgeStatus();
            if (!status.syncing()) {
                if (status.lastSyncError() != null && !status.lastSyncError().isBlank()) {
                    return new SyncResult(false, 0, status.trackedIds(), status.lastSyncError());
                }
                log.info("WhatsApp bridge sync: {} new message(s), {} tracked id(s)",
                    status.lastSyncMessages(), status.trackedIds());
                return new SyncResult(true, status.lastSyncMessages(), status.trackedIds(), null);
            }
            Thread.sleep(syncPollIntervalMs);
        }
        return new SyncResult(false, 0, 0,
            "WhatsApp sync timed out after " + syncTimeoutSeconds + "s — bridge may still be running");
    }

    private record BridgeStatus(boolean syncing, int lastSyncMessages, int trackedIds, String lastSyncError) {}

    private BridgeStatus fetchBridgeStatus() throws IOException {
        Request request = new Request.Builder()
            .url(bridgeUrl + "/status")
            .get()
            .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return new BridgeStatus(true, 0, 0, null);
            }
            JsonNode json = objectMapper.readTree(response.body().string());
            JsonNode lastSync = json.path("lastSync");
            return new BridgeStatus(
                json.path("syncing").asBoolean(false),
                lastSync.path("messagesSynced").asInt(0),
                json.path("trackedIds").asInt(0),
                lastSync.path("error").asText(null)
            );
        }
    }

    private static String parseError(String body, String fallback) {
        if (body == null || body.isBlank()) return fallback;
        if (body.contains("\"error\"")) {
            int start = body.indexOf("\"error\"");
            int colon = body.indexOf(':', start);
            if (colon >= 0) {
                int quoteStart = body.indexOf('"', colon + 1);
                int quoteEnd = body.indexOf('"', quoteStart + 1);
                if (quoteStart >= 0 && quoteEnd > quoteStart) {
                    return body.substring(quoteStart + 1, quoteEnd);
                }
            }
        }
        return fallback;
    }

    private static String escapeJson(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }
}
