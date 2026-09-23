package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Ensures AI summaries and task titles reference the actual message sender,
 * and builds a structured decision trace for the UI.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisAttributionService {

    private static final Pattern GENERIC_BOSS_PREFIX = Pattern.compile(
        "(?i)^(MD|Managing Director)\\s+Khalid Islam(\\s*\\([^)]*\\))?\\s*"
            + "(has|have|sent|shared|requested|is|was|জান|পাঠ|শেয়ার|বল)[^—\\-:.]*[—\\-:.]?\\s*");

    private static final Pattern BOSS_CLAUSE = Pattern.compile(
        "(?i)(MD|Managing Director)\\s+Khalid Islam(\\s*\\([^)]*\\))?\\s*"
            + "(has|have|sent|shared|requested|is|was|জান|পাঠ|শেয়ার|বল|নির্দেশ|WhatsApp)[^—\\-:.]*[—\\-:.]?\\s*");

    private static final List<String> BOSS_MARKERS = List.of(
        "khalid islam", "managing director khalid", "md khalid"
    );

    private final ObjectMapper objectMapper;

    public void apply(IncomingMessage message, Contact sender,
                      SenderIntelligenceService.SenderResolution resolution,
                      AiAnalysisResult result, String taskEligibilityReason) {
        String canonicalSender = buildCanonicalSenderLabel(message, sender);
        String identifier = identifier(message);

        result.setSourceSenderName(rawSenderName(message));
        result.setSourceSenderIdentifier(identifier);
        result.setSenderMatchReason(resolution.matchReason());
        if (sender != null) {
            result.setContactId(sender.getId());
            result.setSenderPriority(sender.getPriority());
        }

        if (result.getSummary() != null && misattributesSender(result.getSummary(), canonicalSender, sender)) {
            String corrected = correctSummary(message, canonicalSender, result.getSummary(), result);
            log.info("Corrected sender misattribution in summary for {} → {}",
                identifier, canonicalSender);
            result.setSummary(corrected);
        }

        result.setDecisionRationale(buildRationaleJson(
            message, sender, resolution, result, taskEligibilityReason, canonicalSender));
    }

    public String buildTaskTitle(IncomingMessage message, Contact sender, AiAnalysisResult result) {
        String who = sender != null ? sender.getName() : buildCanonicalSenderLabel(message, sender);
        String action = result.getReminderLabel();
        if (action == null || action.isBlank()) {
            action = result.getSuggestedAction();
        }
        if (action == null || action.isBlank()) {
            action = "Follow up";
        }
        String detail = truncatePlain(result.getSummary(), 100);
        if (FailedAnalysisGuard.isJunkText(detail)) {
            detail = truncatePlain(message.getContent(), 100);
        }
        if (misattributesSender(detail, who, sender)) {
            detail = truncatePlain(message.getContent(), 100);
        }
        if (detail.toLowerCase(Locale.ROOT).startsWith(who.toLowerCase(Locale.ROOT))) {
            return truncatePlain(detail, 200);
        }
        return who + " — " + action + (detail.isBlank() ? "" : ": " + detail);
    }

    public boolean misattributesSender(String summary, String canonicalSender, Contact sender) {
        if (summary == null || summary.isBlank()) return false;
        String lower = summary.toLowerCase(Locale.ROOT);
        String canonicalLower = canonicalSender.toLowerCase(Locale.ROOT);

        boolean mentionsBoss = BOSS_MARKERS.stream().anyMatch(lower::contains);
        if (!mentionsBoss) return false;

        if (canonicalLower.contains("khalid")) return false;
        if (sender != null && sender.getName() != null
                && sender.getName().toLowerCase(Locale.ROOT).contains("khalid")) {
            return false;
        }
        return true;
    }

    private String buildRationaleJson(IncomingMessage message, Contact sender,
                                       SenderIntelligenceService.SenderResolution resolution,
                                       AiAnalysisResult result, String taskEligibilityReason,
                                       String canonicalSender) {
        try {
            Map<String, Object> root = new LinkedHashMap<>();

            Map<String, Object> senderBlock = new LinkedHashMap<>();
            senderBlock.put("displayName", canonicalSender);
            senderBlock.put("rawName", rawSenderName(message));
            senderBlock.put("identifier", identifier(message));
            senderBlock.put("contactId", sender != null ? sender.getId() : null);
            senderBlock.put("contactName", sender != null ? sender.getName() : null);
            senderBlock.put("matchReason", resolution.matchReason());
            senderBlock.put("priority", resolution.effectivePriority());
            root.put("sender", senderBlock);

            Map<String, Object> decision = new LinkedHashMap<>();
            decision.put("urgency", result.getUrgency());
            decision.put("suggestedAction", result.getSuggestedAction());
            decision.put("model", result.getModelUsed());
            decision.put("reminderMinutes", result.getReminderMinutes());
            decision.put("reminderLabel", result.getReminderLabel());
            if (result.getDelegateContactId() != null) {
                decision.put("delegateContactId", result.getDelegateContactId());
                decision.put("delegateName", result.getDelegateName());
            }
            root.put("decision", decision);

            List<String> steps = new ArrayList<>();
            steps.add("Matched sender via " + resolution.matchReason()
                + " → " + canonicalSender + " (P" + resolution.effectivePriority() + ")");
            steps.add("Claude chose " + result.getSuggestedAction() + " with " + result.getUrgency() + " urgency");
            if (result.getAiRationale() != null && !result.getAiRationale().isBlank()) {
                steps.add("Model rationale: " + result.getAiRationale());
            }
            if (taskEligibilityReason != null && !taskEligibilityReason.isBlank()) {
                steps.add("Task created because: " + taskEligibilityReason);
            }
            root.put("steps", steps);

            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            return "{\"error\":\"failed to build rationale\"}";
        }
    }

    static String buildCanonicalSenderLabel(IncomingMessage message, Contact sender) {
        if (sender != null && sender.getName() != null && !sender.getName().isBlank()) {
            return sender.getName();
        }
        String raw = rawSenderName(message);
        return raw != null && !raw.isBlank() ? raw : "Unknown sender";
    }

    static String correctSummary(IncomingMessage message, String canonicalSender, String summary,
                                 AiAnalysisResult result) {
        String body = stripBossClauses(summary.trim());
        if (body.toLowerCase(Locale.ROOT).startsWith(canonicalSender.toLowerCase(Locale.ROOT))) {
            body = body.substring(canonicalSender.length()).replaceFirst("^[—\\-:.\\s]+", "").trim();
        }
        if (body.isBlank() || stillMisattributes(body, canonicalSender)) {
            body = fallbackContent(message, result);
        }
        if (body.toLowerCase(Locale.ROOT).startsWith(canonicalSender.toLowerCase(Locale.ROOT))) {
            return body;
        }
        return canonicalSender + " — " + body;
    }

    private static String stripBossClauses(String text) {
        String body = GENERIC_BOSS_PREFIX.matcher(text).replaceFirst("").trim();
        body = BOSS_CLAUSE.matcher(body).replaceFirst("").trim();
        return body;
    }

    private static boolean stillMisattributes(String text, String canonicalSender) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (!BOSS_MARKERS.stream().anyMatch(lower::contains)) return false;
        return !canonicalSender.toLowerCase(Locale.ROOT).contains("khalid");
    }

    private static String fallbackContent(IncomingMessage message, AiAnalysisResult result) {
        String content = ClaudeService.trimForAnalysis(message.getContent());
        if (content != null && !content.isBlank()) return content;
        if (result.getReminderLabel() != null && !result.getReminderLabel().isBlank()) {
            return result.getReminderLabel();
        }
        return result.getSuggestedAction() != null ? result.getSuggestedAction() : "Follow up required";
    }

    private static String rawSenderName(IncomingMessage message) {
        if (message.getSenderName() != null && !message.getSenderName().isBlank()) {
            return message.getSenderName().trim();
        }
        if (message.getSenderEmail() != null && !message.getSenderEmail().isBlank()) {
            return message.getSenderEmail().trim();
        }
        return message.getSenderPhone();
    }

    private static String identifier(IncomingMessage message) {
        if (message.getSenderEmail() != null && !message.getSenderEmail().isBlank()) {
            return message.getSenderEmail().trim();
        }
        if (message.getSenderPhone() != null && !message.getSenderPhone().isBlank()) {
            return message.getSenderPhone().trim();
        }
        return null;
    }

    private static String truncatePlain(String s, int max) {
        if (s == null || s.isBlank()) return "";
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }
}
