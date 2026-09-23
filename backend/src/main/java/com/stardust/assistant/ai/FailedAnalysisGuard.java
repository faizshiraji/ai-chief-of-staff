package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.dto.AiAnalysisResult;

import java.util.Locale;

/** Detects Claude/API failures that must not become user-facing tasks. */
public final class FailedAnalysisGuard {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FailedAnalysisGuard() {}

    public static boolean isFailedAnalysis(AiAnalysisResult analysis) {
        if (analysis == null) return true;
        return AnalysisStatus.isFailed(analysis.getAnalysisStatus());
    }

    public static boolean isJunkText(String text) {
        if (text == null || text.isBlank()) return false;
        String trimmed = text.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if (trimmed.startsWith("{") && lower.contains("\"type\":\"error\"")) return true;
        if (trimmed.startsWith("{") && lower.contains("\"type\": \"error\"")) return true;
        if (lower.contains("rate_limit_error")) return true;
        if (lower.contains("authentication_error")) return true;
        if (lower.contains("overloaded_error")) return true;
        if (lower.contains("invalid x-api-key")) return true;
        if (lower.contains("exceed your organization's rate limit")) return true;
        if (lower.contains("requests per minute")) return true;

        return false;
    }

    public static boolean shouldSkipTaskCreation(AiAnalysisResult analysis) {
        if (isFailedAnalysis(analysis)) return true;
        return isJunkText(analysis.getSummary())
            || isJunkText(analysis.getActionDetail())
            || isJunkText(analysis.getSummaryBn())
            || isJunkText(analysis.getActionDetailBn());
    }

    /** Pull a human-readable message from an Anthropic error JSON body. */
    public static String extractApiErrorMessage(String body) {
        if (body == null || body.isBlank()) return "Unknown API error";
        String trimmed = body.trim();
        if (!trimmed.startsWith("{")) return truncate(trimmed, 200);
        try {
            JsonNode root = MAPPER.readTree(trimmed);
            if ("error".equals(root.path("type").asText())) {
                String msg = root.path("error").path("message").asText(null);
                if (msg != null && !msg.isBlank()) return truncate(msg, 200);
            }
            String msg = root.path("error").path("message").asText(null);
            if (msg != null && !msg.isBlank()) return truncate(msg, 200);
        } catch (Exception ignored) {
            // fall through
        }
        return truncate(trimmed, 200);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
