package com.stardust.assistant.settings.claude;

import lombok.RequiredArgsConstructor;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ClaudeSettingsService {

    private final ClaudeSettingsRepository repository;
    private final OkHttpClient httpClient = new OkHttpClient();

    @Value("${claude.api.key:}")
    private String defaultApiKey;

    @Value("${claude.api.url:https://api.anthropic.com/v1/messages}")
    private String defaultApiUrl;

    @Value("${claude.api.version:2023-06-01}")
    private String defaultApiVersion;

    @Value("${claude.model.haiku:claude-haiku-4-5}")
    private String defaultHaikuModel;

    @Value("${claude.model.sonnet:claude-sonnet-4-6}")
    private String defaultSonnetModel;

    @Value("${claude.routing.sonnet-priority-threshold:1}")
    private int defaultSonnetThreshold;

    public ClaudeSettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            ClaudeSettings s = new ClaudeSettings();
            s.setId(1L);
            return repository.save(s);
        });
    }

    public ClaudeRuntimeConfig getRuntimeConfig() {
        ClaudeSettings s = getOrCreate();
        String key = firstNonBlank(s.getApiKey(), defaultApiKey);
        return ClaudeRuntimeConfig.builder()
            .apiKey(key)
            .apiUrl(firstNonBlank(s.getApiUrl(), defaultApiUrl))
            .apiVersion(firstNonBlank(s.getApiVersion(), defaultApiVersion))
            .haikuModel(firstNonBlank(s.getHaikuModel(), defaultHaikuModel))
            .sonnetModel(firstNonBlank(s.getSonnetModel(), defaultSonnetModel))
            .sonnetPriorityThreshold(s.getSonnetPriorityThreshold() > 0
                ? s.getSonnetPriorityThreshold() : defaultSonnetThreshold)
            .enabled(s.isEnabled())
            .build();
    }

    public boolean isConfigured() {
        return getRuntimeConfig().isConfigured();
    }

    public ClaudeSettingsDto getDto() {
        ClaudeSettings s = getOrCreate();
        ClaudeRuntimeConfig runtime = getRuntimeConfig();
        ClaudeSettingsDto dto = new ClaudeSettingsDto();
        dto.setApiKeySet(s.getApiKey() != null && !s.getApiKey().isBlank());
        dto.setApiUrl(runtime.getApiUrl());
        dto.setApiVersion(runtime.getApiVersion());
        dto.setHaikuModel(runtime.getHaikuModel());
        dto.setSonnetModel(runtime.getSonnetModel());
        dto.setSonnetPriorityThreshold(runtime.getSonnetPriorityThreshold());
        dto.setEnabled(runtime.isEnabled());
        dto.setConfigured(runtime.isConfigured());
        dto.setRegisterModel(s.getRegisterModel());
        return dto;
    }

    @Transactional
    public ClaudeSettingsDto save(ClaudeSettingsRequest request) {
        ClaudeSettings s = getOrCreate();
        if (request.getApiKey() != null && !request.getApiKey().isBlank()) {
            s.setApiKey(request.getApiKey().trim());
        }
        if (request.getApiUrl() != null && !request.getApiUrl().isBlank()) {
            s.setApiUrl(request.getApiUrl().trim());
        }
        if (request.getApiVersion() != null && !request.getApiVersion().isBlank()) {
            s.setApiVersion(request.getApiVersion().trim());
        }
        if (request.getHaikuModel() != null && !request.getHaikuModel().isBlank()) {
            s.setHaikuModel(request.getHaikuModel().trim());
        }
        if (request.getSonnetModel() != null && !request.getSonnetModel().isBlank()) {
            s.setSonnetModel(request.getSonnetModel().trim());
        }
        if (request.getRegisterModel() != null) {
            s.setRegisterModel(request.getRegisterModel().isBlank() ? null : request.getRegisterModel().trim());
        }
        if (request.getSonnetPriorityThreshold() != null) {
            s.setSonnetPriorityThreshold(request.getSonnetPriorityThreshold());
        }
        if (request.getEnabled() != null) {
            s.setEnabled(request.getEnabled());
        }
        repository.save(s);
        return getDto();
    }

    public Map<String, Object> testConnection(ClaudeSettingsRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (request != null && request.getApiKey() != null && !request.getApiKey().isBlank()) {
            save(request);
        }
        ClaudeRuntimeConfig cfg = getRuntimeConfig();
        if (!cfg.isConfigured()) {
            result.put("success", false);
            result.put("message", "Claude API key is not configured");
            return result;
        }
        try {
            String body = """
                {"model":"%s","max_tokens":16,"messages":[{"role":"user","content":"Reply OK"}]}
                """.formatted(cfg.getHaikuModel());
            Request httpReq = new Request.Builder()
                .url(cfg.getApiUrl())
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(body, MediaType.get("application/json")))
                .build();
            try (Response response = httpClient.newCall(httpReq).execute()) {
                String respBody = response.body() != null ? response.body().string() : "";
                result.put("success", response.isSuccessful());
                result.put("httpStatus", response.code());
                result.put("message", response.isSuccessful()
                    ? "Claude API connection successful"
                    : "Claude API error: HTTP " + response.code());
                if (!response.isSuccessful()) {
                    result.put("detail", respBody.length() > 300 ? respBody.substring(0, 300) : respBody);
                }
            }
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "Connection failed: " + e.getMessage());
        }
        return result;
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) return primary;
        return fallback;
    }
}
