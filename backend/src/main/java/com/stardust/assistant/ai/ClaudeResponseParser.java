package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MessageStoreService;
import lombok.extern.slf4j.Slf4j;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public final class ClaudeResponseParser {

    private static final Pattern JSON_BLOCK = Pattern.compile("\\{[\\s\\S]*}", Pattern.DOTALL);

    private ClaudeResponseParser() {}

    public static AiAnalysisResult parse(String responseBody, String modelUsed, ObjectMapper objectMapper) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);

            if (root.has("type") && "error".equals(root.path("type").asText())) {
                return apiErrorResult(root.path("error").path("message").asText("Unknown API error"), modelUsed);
            }

            String text = extractAssistantText(root);
            if (text == null || text.isBlank()) {
                return parseError("Empty assistant content", modelUsed);
            }

            JsonNode data = parseAnalysisJson(objectMapper, text);
            return buildResult(data, root, modelUsed);
        } catch (Exception e) {
            log.error("Failed to parse Claude response: {}", e.getMessage());
            AiAnalysisResult fallback = AiAnalysisResult.fallback(new IncomingMessage());
            fallback.setAnalysisStatus(AnalysisStatus.PARSE_ERROR);
            fallback.setLastError(truncate(e.getMessage(), 500));
            fallback.setModelUsed(modelUsed);
            return fallback;
        }
    }

    public static AiAnalysisResult apiErrorResult(int httpStatus, String body, String modelUsed) {
        AiAnalysisResult result = AiAnalysisResult.fallback(new IncomingMessage());
        result.setAnalysisStatus(AnalysisStatus.apiError(httpStatus));
        String message = FailedAnalysisGuard.extractApiErrorMessage(body);
        result.setSummary(message);
        result.setLastError(truncate(message, 500));
        result.setModelUsed(modelUsed);
        return result;
    }

    private static AiAnalysisResult apiErrorResult(String message, String modelUsed) {
        AiAnalysisResult result = AiAnalysisResult.fallback(new IncomingMessage());
        result.setAnalysisStatus(AnalysisStatus.API_ERROR);
        result.setLastError(truncate(message, 500));
        result.setSummary(truncate(message, 200));
        result.setModelUsed(modelUsed);
        return result;
    }

    private static AiAnalysisResult parseError(String message, String modelUsed) {
        AiAnalysisResult result = AiAnalysisResult.fallback(new IncomingMessage());
        result.setAnalysisStatus(AnalysisStatus.PARSE_ERROR);
        result.setLastError(truncate(message, 500));
        result.setSummary(message);
        result.setModelUsed(modelUsed);
        return result;
    }

    public static boolean isTruncated(String responseBody, ObjectMapper objectMapper) {
        if (responseBody == null || responseBody.isBlank()) return false;
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return "max_tokens".equals(root.path("stop_reason").asText());
        } catch (Exception e) {
            return false;
        }
    }

    public static String extractAssistantText(JsonNode root) {
        JsonNode content = root.path("content");
        if (!content.isArray() || content.isEmpty()) {
            return null;
        }
        for (JsonNode block : content) {
            if ("text".equals(block.path("type").asText()) && block.has("text")) {
                return block.path("text").asText();
            }
        }
        JsonNode first = content.get(0);
        return first != null && first.has("text") ? first.path("text").asText() : null;
    }

    static String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    public static JsonNode parseAnalysisJson(ObjectMapper objectMapper, String text) throws Exception {
        String cleaned = stripMarkdownFences(text);
        try {
            return objectMapper.readTree(cleaned);
        } catch (Exception first) {
            Matcher matcher = JSON_BLOCK.matcher(cleaned);
            if (matcher.find()) {
                return objectMapper.readTree(matcher.group());
            }
            throw first;
        }
    }

    private static AiAnalysisResult buildResult(JsonNode data, JsonNode root, String modelUsed) {
        AiAnalysisResult result = new AiAnalysisResult();
        result.setUrgency(data.path("urgency").asText("MEDIUM"));
        result.setSuggestedAction(data.path("suggested_action").asText("TASK"));
        result.setSummary(data.path("summary").asText());
        result.setSummaryBn(data.path("summary_bn").asText(null));
        result.setActionDetail(data.path("action_detail").asText());
        result.setActionDetailBn(data.path("action_detail_bn").asText(null));
        result.setDraftReply(data.path("draft_reply").asText());
        result.setReminderMinutes(data.path("reminder_minutes").asInt(120));
        result.setReminderLabel(data.path("reminder_label").asText());
        result.setAiRationale(data.path("decision_rationale").asText(null));
        result.setModelUsed(modelUsed);
        result.setAnalysisStatus(AnalysisStatus.ANALYZED);
        String projectHint = data.path("project_hint").asText(null);
        if (projectHint != null && !projectHint.isBlank() && !"null".equalsIgnoreCase(projectHint)) {
            result.setProjectHint(projectHint.trim());
        }

        JsonNode delegate = data.path("delegate_to");
        if (!delegate.isMissingNode() && delegate.path("contact_id").asInt(0) > 0) {
            result.setDelegateContactId(delegate.path("contact_id").asLong());
            result.setDelegateName(delegate.path("name").asText());
            result.setDelegateMessage(delegate.path("suggested_message").asText());
        }

        JsonNode usage = root.path("usage");
        int inputTokens = usage.path("input_tokens").asInt(0);
        int outputTokens = usage.path("output_tokens").asInt(0);
        int cacheReadTokens = usage.path("cache_read_input_tokens").asInt(0);
        result.setInputTokens(inputTokens);
        result.setOutputTokens(outputTokens);
        result.setCacheReadTokens(cacheReadTokens);
        result.setEstimatedCostUsd(MessageStoreService.estimateCost(modelUsed, inputTokens, outputTokens));

        return result;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
