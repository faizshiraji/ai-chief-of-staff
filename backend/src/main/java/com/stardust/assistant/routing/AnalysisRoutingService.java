package com.stardust.assistant.routing;

import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.ai.ClaudeService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisRoutingService {

    private final RulesFilterService rulesFilterService;
    private final MlSidecarClient mlSidecarClient;
    private final ClaudeService claudeService;
    private final ClaudeSettingsService claudeSettingsService;
    private final ExtractiveSummaryService extractiveSummaryService;
    private final DeadlineExtractor deadlineExtractor;

    @Value("${routing.ml.confidence-threshold:0.90}")
    private double confidenceThreshold;

    @Value("${routing.draft.auto-high-reply-only:false}")
    private boolean autoHighReplyOnly;

    /**
     * Rules → ML → LLM. Fail-safe: any ML error/timeout → LLM.
     * P1 / sonnet threshold always LLM. Predicted HIGH always LLM.
     */
    public AiAnalysisResult analyze(
        IncomingMessage message,
        Long recordId,
        String messageSource,
        Contact sender,
        int effectivePriority
    ) {
        RulesFilterService.Decision rules = rulesFilterService.evaluate(message, sender, effectivePriority);

        if (rulesFilterService.shouldSkipLlm(rules)) {
            return ruleSkipResult(message, rules.reason());
        }

        MlSidecarClient.ClassifyResponse ml = null;
        if (mlSidecarClient.isEnabled()) {
            ml = classifySafe(message, effectivePriority);
        }

        boolean forceLlm = effectivePriority <= claudeSettingsService.getRuntimeConfig().getSonnetPriorityThreshold();
        boolean mlConfident = ml != null
            && ml.getConfidence() != null
            && ml.getConfidence().doubleValue() >= confidenceThreshold
            && ml.getUrgency() != null
            && !"HIGH".equalsIgnoreCase(ml.getUrgency());

        MlSidecarClient.Mode mlMode = mlSidecarClient.mode();

        if (mlMode == MlSidecarClient.Mode.ON && mlConfident && !forceLlm) {
            return mlOnlyResult(message, ml);
        }

        AiAnalysisResult llm = claudeService.analyzeMessage(message, recordId, messageSource);
        applyRoutedToFromModel(llm);
        if (ml != null) {
            llm.setMlUrgency(ml.getUrgency());
            llm.setMlAction(ml.getAction());
            llm.setMlConfidence(ml.getConfidence());
            llm.setMlModelVersion(ml.getModelVersion());
        }
        if (rulesFilterService.isShadowSkip(rules)) {
            llm.setSkipReason(rules.reason());
            log.info("Rules SHADOW skip reason={} recordId={}", rules.reason(), recordId);
        }
        if (autoHighReplyOnly) {
            stripDraftUnlessHighReply(llm);
        }
        return llm;
    }

    private AiAnalysisResult ruleSkipResult(IncomingMessage message, String reason) {
        AiAnalysisResult r = new AiAnalysisResult();
        r.setUrgency("LOW");
        r.setSuggestedAction("IGNORE");
        r.setSummary(extractiveSummaryService.summarize(message.getContent()));
        r.setActionDetail("Skipped by rule: " + reason);
        r.setRoutedTo(RoutedTo.RULE_SKIP);
        r.setSkipReason(reason);
        r.setAnalysisStatus(AnalysisStatus.ANALYZED);
        r.setModelUsed("rules");
        r.setReminderMinutes(0);
        return r;
    }

    private AiAnalysisResult mlOnlyResult(IncomingMessage message, MlSidecarClient.ClassifyResponse ml) {
        AiAnalysisResult r = new AiAnalysisResult();
        r.setUrgency(normalizeUrgency(ml.getUrgency()));
        r.setSuggestedAction(normalizeAction(ml.getAction()));
        r.setSummary(extractiveSummaryService.summarize(message.getContent()));
        r.setActionDetail("ML classification (confidence " + ml.getConfidence() + ")");
        r.setRoutedTo(RoutedTo.ML);
        r.setMlUrgency(ml.getUrgency());
        r.setMlAction(ml.getAction());
        r.setMlConfidence(ml.getConfidence());
        r.setMlModelVersion(ml.getModelVersion());
        r.setAnalysisStatus(AnalysisStatus.ANALYZED);
        r.setModelUsed("ml:" + (ml.getModelVersion() != null ? ml.getModelVersion() : "unknown"));
        deadlineExtractor.extract(message.getContent(), message.getReceivedAt() != null
                ? message.getReceivedAt() : LocalDateTime.now())
            .ifPresent(d -> {
                r.setReminderMinutes(d.reminderMinutes());
                r.setReminderLabel(d.label());
            });
        if (r.getReminderMinutes() <= 0) {
            r.setReminderMinutes(240);
            r.setReminderLabel("Follow up");
        }
        // No draft on ML path
        r.setDraftReply(null);
        return r;
    }

    private MlSidecarClient.ClassifyResponse classifySafe(IncomingMessage message, int priority) {
        MlSidecarClient.ClassifyRequest req = new MlSidecarClient.ClassifyRequest();
        req.setText(message.getContent() != null ? message.getContent() : "");
        req.setSenderPriority(priority);
        String channel = message.getSource() != null && message.getSource().toLowerCase(Locale.ROOT).contains("whatsapp")
            ? "whatsapp" : "email";
        req.setChannel(channel);
        LocalDateTime at = message.getReceivedAt() != null ? message.getReceivedAt() : LocalDateTime.now();
        req.setHour(at.getHour());
        String body = message.getContent() != null ? message.getContent().trim() : "";
        req.setWordCount(body.isEmpty() ? 0 : body.split("\\s+").length);
        req.setHasMedia(message.isHasMedia());
        return mlSidecarClient.classify(req);
    }

    private void applyRoutedToFromModel(AiAnalysisResult llm) {
        String model = llm.getModelUsed() != null ? llm.getModelUsed().toLowerCase(Locale.ROOT) : "";
        if (AnalysisStatus.FALLBACK.equalsIgnoreCase(llm.getAnalysisStatus()) || model.contains("fallback")) {
            llm.setRoutedTo(RoutedTo.FALLBACK);
        } else if (model.contains("sonnet")) {
            llm.setRoutedTo(RoutedTo.SONNET);
        } else if (model.contains("haiku")) {
            llm.setRoutedTo(RoutedTo.HAIKU);
        } else {
            llm.setRoutedTo(RoutedTo.HAIKU);
        }
    }

    private void stripDraftUnlessHighReply(AiAnalysisResult llm) {
        boolean keep = "HIGH".equalsIgnoreCase(llm.getUrgency())
            && llm.getSuggestedAction() != null
            && llm.getSuggestedAction().toUpperCase(Locale.ROOT).contains("REPLY");
        if (!keep) {
            llm.setDraftReply(null);
        }
    }

    private static String normalizeUrgency(String u) {
        if (u == null) return "MEDIUM";
        String x = u.trim().toUpperCase(Locale.ROOT);
        if (x.equals("HIGH") || x.equals("MEDIUM") || x.equals("LOW")) return x;
        return "MEDIUM";
    }

    private static String normalizeAction(String a) {
        if (a == null) return "IGNORE";
        return a.trim().toUpperCase(Locale.ROOT);
    }
}
