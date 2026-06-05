package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.intelligence.UrgencyScoringService;
import com.stardust.assistant.memory.ContactMemoryService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.cost.CostTrackingService;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClaudeService {

    @Value("${claude.api.timeout-seconds:120}")
    private int apiTimeoutSeconds;

    private final ObjectMapper objectMapper;
    private final PromptAssemblyService promptAssemblyService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final UrgencyScoringService urgencyScoringService;
    private final ContactMemoryService contactMemoryService;
    private final ClaudeSettingsService claudeSettingsService;
    private final CostTrackingService costTrackingService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final AuditService auditService;

    private OkHttpClient httpClient;

    @jakarta.annotation.PostConstruct
    void initHttpClient() {
        int seconds = Math.max(30, apiTimeoutSeconds);
        httpClient = new OkHttpClient.Builder()
            .connectTimeout(seconds, TimeUnit.SECONDS)
            .readTimeout(seconds, TimeUnit.SECONDS)
            .writeTimeout(seconds, TimeUnit.SECONDS)
            .build();
    }

    public AiAnalysisResult analyzeMessage(IncomingMessage message) {
        return analyzeMessage(message, null, null);
    }

    public AiAnalysisResult analyzeMessage(IncomingMessage message, Long recordId, String messageSource) {
        long startMs = System.currentTimeMillis();
        ClaudeRuntimeConfig cfg = claudeSettingsService.getRuntimeConfig();

        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
        Contact sender = resolution.contact();
        int effectivePriority = resolution.effectivePriority();

        String modelToUse = effectivePriority <= cfg.getSonnetPriorityThreshold()
            ? cfg.getSonnetModel() : cfg.getHaikuModel();
        log.info("Message from priority-{} sender ({}) → using {}",
            effectivePriority, resolution.matchReason(), modelToUse);

        AiAnalysisResult result = callClaude(message, sender, effectivePriority, recordId, messageSource, modelToUse, cfg);

        if (recordId != null) {
            auditService.log("AI_ANALYZED", "MESSAGE", recordId,
                "Urgency " + result.getUrgency() + " via " + modelToUse,
                result.getSummary());
        }

        UrgencyScoringService.UrgencyAdjustment adjustment = urgencyScoringService.adjust(result, sender, message);
        if (!adjustment.signals().isEmpty()) {
            log.info("Urgency adjusted to {} — signals: {}", adjustment.adjustedUrgency(), adjustment.signals());
        }

        result.setProcessingLatencyMs(System.currentTimeMillis() - startMs);
        result.setSenderPriority(effectivePriority);
        result.setContactId(sender != null ? sender.getId() : null);
        if (result.getAnalysisStatus() == null) {
            result.setAnalysisStatus("ANALYZED");
        }

        contactMemoryService.recordInteraction(sender, message, result);
        return result;
    }

    private AiAnalysisResult callClaude(IncomingMessage msg, Contact sender, int effectivePriority,
                                         Long recordId, String messageSource, String model,
                                         ClaudeRuntimeConfig cfg) {
        if (reliabilitySettingsService.isPauseAi()) {
            log.warn("AI paused — using fallback analysis");
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus("AI_PAUSED");
            return fallback;
        }

        if (!cfg.isConfigured() || !cfg.isEnabled()) {
            log.warn("Claude API key not configured — using fallback analysis");
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus("API_KEY_MISSING");
            return fallback;
        }

        CostTrackingService.CostCheckResult costCheck = costTrackingService.checkBeforeApiCall();
        if (!costCheck.isAllowed() && !costCheck.isDefer()) {
            log.warn("Claude API blocked — {}", costCheck.getReason());
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus("COST_LIMIT");
            fallback.setSummary(costCheck.getReason());
            return fallback;
        }

        try {
            String requestBody = promptAssemblyService.buildRequestBody(
                msg, sender, effectivePriority, recordId, messageSource, model);

            Request request = new Request.Builder()
                .url(cfg.getApiUrl())
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("anthropic-beta", "prompt-caching-2024-07-31")
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody, MediaType.get("application/json")))
                .build();

            try (Response response = httpClient.newCall(request).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("Claude API HTTP {} — {}", response.code(), truncate(body, 300));
                    auditService.log("AI_API_ERROR", "MESSAGE", recordId,
                        "HTTP " + response.code(), truncate(body, 300));
                    return ClaudeResponseParser.apiErrorResult(response.code(), body, model);
                }
                return ClaudeResponseParser.parse(body, model, objectMapper);
            }
        } catch (Exception e) {
            log.error("Claude API call failed: {}", e.getMessage());
            auditService.log("AI_API_ERROR", "MESSAGE", recordId, "API call failed", e.getMessage());
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus("API_ERROR");
            return fallback;
        }
    }

    public boolean shouldDeferForCostLimit() {
        CostTrackingService.CostCheckResult check = costTrackingService.checkBeforeApiCall();
        return check.isDefer();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    static String trimForAnalysis(String content) {
        if (content == null) return "";
        if (content.length() <= 500) return content;
        return content.substring(0, 500) + "... [truncated]";
    }
}
