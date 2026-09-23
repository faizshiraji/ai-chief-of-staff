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
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClaudeService {

    @Value("${claude.api.timeout-seconds:120}")
    private int apiTimeoutSeconds;

    @Value("${claude.api.max-attempts:5}")
    private int maxAttempts;

    @Value("${claude.api.max-body-chars:4000}")
    private int maxBodyChars;

    @Value("${claude.api.max-tokens:800}")
    private int maxTokens;

    @Value("${claude.api.max-tokens-raised:1600}")
    private int maxTokensRaised;

    private final ObjectMapper objectMapper;
    private final PromptAssemblyService promptAssemblyService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final UrgencyScoringService urgencyScoringService;
    private final ContactMemoryService contactMemoryService;
    private final ClaudeSettingsService claudeSettingsService;
    private final CostTrackingService costTrackingService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final AuditService auditService;
    private final ClaudeCircuitBreaker circuitBreaker;
    private final ClaudeCallGate callGate;
    private final NotificationService notificationService;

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
            result.setAnalysisStatus(AnalysisStatus.ANALYZED);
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
            fallback.setAnalysisStatus(AnalysisStatus.AI_PAUSED);
            return fallback;
        }

        if (!cfg.isConfigured() || !cfg.isEnabled()) {
            log.warn("Claude API key not configured — using fallback analysis");
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus(AnalysisStatus.API_KEY_MISSING);
            return fallback;
        }

        CostTrackingService.CostCheckResult costCheck = costTrackingService.checkBeforeApiCall();
        if (!costCheck.isAllowed() && !costCheck.isDefer()) {
            log.warn("Claude API blocked — {}", costCheck.getReason());
            AiAnalysisResult fallback = AiAnalysisResult.fallback(msg);
            fallback.setAnalysisStatus(AnalysisStatus.COST_LIMIT);
            fallback.setSummary(costCheck.getReason());
            fallback.setLastError(truncate(costCheck.getReason(), 500));
            return fallback;
        }

        String cleaned = InputHygiene.prepare(msg.getContent(), msg.isHasMedia(), maxBodyChars);
        if (cleaned == null) {
            AiAnalysisResult skipped = AiAnalysisResult.fallback(msg);
            skipped.setAnalysisStatus(AnalysisStatus.SKIPPED_EMPTY);
            skipped.setSummary("Skipped empty message");
            skipped.setLastError("Empty message body");
            return skipped;
        }
        msg.setContent(cleaned);

        BigDecimal cap = claudeSettingsService.getOrCreate().getDailyBudgetUsd();
        if (cap != null && cap.signum() > 0 && costTrackingService.todaySpend().compareTo(cap) >= 0) {
            boolean wasOpen = circuitBreaker.isOpen();
            circuitBreaker.forceOpen();
            if (!wasOpen) {
                notificationService.sendCostAlert(
                    "Claude daily budget reached",
                    "Estimated spend hit the daily budget. Calls resume after the circuit window.");
            }
            return pendingRetry(msg, model, "Daily Claude budget reached");
        }

        if (!circuitBreaker.allowCall()) {
            return pendingRetry(msg, model, "Claude circuit breaker is open");
        }

        int tokens = maxTokens;
        boolean raisedForTruncation = false;
        int attempts = Math.max(1, maxAttempts);
        String lastFailure = "Claude API call failed";

        for (int attempt = 1; attempt <= attempts; attempt++) {
            boolean permitHeld = false;
            try {
                callGate.acquire();
                permitHeld = true;
                String requestBody = promptAssemblyService.buildRequestBody(
                    msg, sender, effectivePriority, recordId, messageSource, model, tokens);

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
                        if (ClaudeApiClassifier.isCreditExhausted(response.code(), body)) {
                            throw new CreditExhaustedException(FailedAnalysisGuard.extractApiErrorMessage(body));
                        }
                        if (ClaudeApiClassifier.isRetryableHttp(response.code()) && attempt < attempts) {
                            circuitBreaker.recordFailure(false);
                            lastFailure = "HTTP " + response.code();
                            if (sleepBeforeRetry(attempt, response.header("Retry-After"))) {
                                return pendingRetry(msg, model, "Interrupted while calling Claude");
                            }
                            continue;
                        }
                        if (ClaudeApiClassifier.isRetryableHttp(response.code())) {
                            circuitBreaker.recordFailure(false);
                            return pendingRetry(msg, model, "HTTP " + response.code() + " after " + attempts + " attempts");
                        }
                        circuitBreaker.recordFailure(false);
                        AiAnalysisResult terminal = ClaudeResponseParser.apiErrorResult(response.code(), body, model);
                        terminal.setLastError(truncate(FailedAnalysisGuard.extractApiErrorMessage(body), 500));
                        return terminal;
                    }
                    if (!raisedForTruncation && ClaudeResponseParser.isTruncated(body, objectMapper)) {
                        raisedForTruncation = true;
                        tokens = maxTokensRaised;
                        attempt--;
                        continue;
                    }
                    circuitBreaker.recordSuccess();
                    AiAnalysisResult parsed = ClaudeResponseParser.parse(body, model, objectMapper);
                    if (parsed.getLastError() == null && AnalysisStatus.PARSE_ERROR.equals(parsed.getAnalysisStatus())) {
                        parsed.setLastError("Could not parse Claude response");
                    }
                    return parsed;
                }
            } catch (CreditExhaustedException e) {
                boolean opened = circuitBreaker.recordFailure(true);
                if (opened) {
                    notificationService.sendCostAlert(
                        "Claude credit balance too low",
                        "Calls are paused for the circuit window and will retry. Pause AI is unchanged.");
                }
                log.warn("Anthropic credit exhausted — circuit opened, status PENDING_RETRY");
                return pendingRetry(msg, model, e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return pendingRetry(msg, model, "Interrupted while calling Claude");
            } catch (Exception e) {
                log.error("Claude API call failed: {}", e.getMessage());
                auditService.log("AI_API_ERROR", "MESSAGE", recordId, "API call failed", e.getMessage());
                lastFailure = e.getMessage() != null ? e.getMessage() : "Claude API call failed";
                circuitBreaker.recordFailure(false);
                if (attempt < attempts) {
                    if (sleepBeforeRetry(attempt, null)) {
                        return pendingRetry(msg, model, "Interrupted while calling Claude");
                    }
                    continue;
                }
                return pendingRetry(msg, model, lastFailure);
            } finally {
                if (permitHeld) {
                    callGate.release();
                }
            }
        }
        return pendingRetry(msg, model, lastFailure);
    }

    private AiAnalysisResult pendingRetry(IncomingMessage msg, String model, String reason) {
        AiAnalysisResult result = AiAnalysisResult.fallback(msg);
        result.setAnalysisStatus(AnalysisStatus.PENDING_RETRY);
        result.setModelUsed(model);
        result.setLastError(truncate(reason, 500));
        result.setSummary("Analysis will retry");
        return result;
    }

    /** @return true when the wait was interrupted */
    private boolean sleepBeforeRetry(int attempt, String retryAfter) {
        long jitter = ThreadLocalRandom.current().nextLong(0, 250);
        long delay = ClaudeRetryDelay.millis(attempt, retryAfter, jitter);
        log.info("Retrying Claude API in {} ms (attempt {})", delay, attempt);
        try {
            Thread.sleep(delay);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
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
