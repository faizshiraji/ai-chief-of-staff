package com.stardust.assistant.routing;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ExtractiveSummaryService {

    private static final Pattern GREETING = Pattern.compile(
        "(?i)^(hi|hello|hey|dear|assalamu\\s*alaikum|salam|good\\s*(morning|afternoon|evening))\\b.*");

    public String summarize(String body) {
        if (body == null || body.isBlank()) return "";
        String cleaned = body.replaceAll("\\s+", " ").trim();
        int words = cleaned.isEmpty() ? 0 : cleaned.split("\\s+").length;
        if (words < 30) {
            return cleaned.length() > 500 ? cleaned.substring(0, 500) : cleaned;
        }
        if (words <= 150) {
            return firstMeaningfulSentence(cleaned);
        }
        // Longer: still extractive first sentence; caller may escalate to LLM
        return firstMeaningfulSentence(cleaned);
    }

    public boolean needsLlmSummary(String body) {
        if (body == null || body.isBlank()) return false;
        int words = body.trim().split("\\s+").length;
        return words > 150;
    }

    String firstMeaningfulSentence(String text) {
        String[] parts = text.split("(?<=[.!?।])\\s+");
        for (String part : parts) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            if (GREETING.matcher(p).matches() && p.split("\\s+").length <= 8) continue;
            return p.length() > 400 ? p.substring(0, 400) : p;
        }
        return text.length() > 400 ? text.substring(0, 400) : text;
    }
}
