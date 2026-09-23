package com.stardust.assistant.routing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class MlSidecarClient {

    public enum Mode { OFF, SHADOW, ON }

    private final ObjectMapper objectMapper;

    @Value("${routing.ml.mode:OFF}")
    private String modeRaw;

    @Value("${routing.ml.url:http://ml-sidecar:8091}")
    private String baseUrl;

    @Value("${routing.ml.timeout-ms:2000}")
    private int timeoutMs;

    private OkHttpClient http;

    @jakarta.annotation.PostConstruct
    void init() {
        int ms = Math.max(200, timeoutMs);
        http = new OkHttpClient.Builder()
            .connectTimeout(ms, TimeUnit.MILLISECONDS)
            .readTimeout(ms, TimeUnit.MILLISECONDS)
            .writeTimeout(ms, TimeUnit.MILLISECONDS)
            .callTimeout(ms, TimeUnit.MILLISECONDS)
            .build();
    }

    public Mode mode() {
        try {
            return Mode.valueOf(modeRaw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return Mode.OFF;
        }
    }

    public boolean isEnabled() {
        return mode() != Mode.OFF;
    }

    /** Returns null on any failure (fail-safe). */
    public ClassifyResponse classify(ClassifyRequest request) {
        if (!isEnabled()) return null;
        try {
            String json = objectMapper.writeValueAsString(request);
            Request httpReq = new Request.Builder()
                .url(trimSlash(baseUrl) + "/classify")
                .post(RequestBody.create(json, MediaType.parse("application/json")))
                .build();
            try (Response resp = http.newCall(httpReq).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) {
                    log.warn("ML classify HTTP {}", resp.code());
                    return null;
                }
                return objectMapper.readValue(resp.body().string(), ClassifyResponse.class);
            }
        } catch (Exception e) {
            log.warn("ML classify failed (fail-safe to LLM): {}", e.toString());
            return null;
        }
    }

    public float[][] embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) return new float[0][];
        try {
            String json = objectMapper.writeValueAsString(java.util.Map.of("texts", texts));
            Request httpReq = new Request.Builder()
                .url(trimSlash(baseUrl) + "/embed")
                .post(RequestBody.create(json, MediaType.parse("application/json")))
                .build();
            try (Response resp = http.newCall(httpReq).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) return null;
                JsonNode root = objectMapper.readTree(resp.body().string());
                JsonNode vectors = root.get("vectors");
                if (vectors == null || !vectors.isArray()) return null;
                float[][] out = new float[vectors.size()][];
                for (int i = 0; i < vectors.size(); i++) {
                    JsonNode row = vectors.get(i);
                    out[i] = new float[row.size()];
                    for (int j = 0; j < row.size(); j++) {
                        out[i][j] = (float) row.get(j).asDouble();
                    }
                }
                return out;
            }
        } catch (Exception e) {
            log.warn("ML embed failed: {}", e.toString());
            return null;
        }
    }

    public boolean healthy() {
        try {
            Request httpReq = new Request.Builder()
                .url(trimSlash(baseUrl) + "/health")
                .get()
                .build();
            try (Response resp = http.newCall(httpReq).execute()) {
                return resp.isSuccessful();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @Data
    public static class ClassifyRequest {
        private String text;
        private int senderPriority;
        private String channel;
        private int hour;
        private int wordCount;
        private boolean hasMedia;
    }

    @Data
    public static class ClassifyResponse {
        private String urgency;
        private String action;
        private BigDecimal confidence;
        private String modelVersion;
    }
}
