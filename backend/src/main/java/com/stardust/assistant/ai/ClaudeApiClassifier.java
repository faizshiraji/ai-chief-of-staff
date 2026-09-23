package com.stardust.assistant.ai;

/** Classifies Anthropic HTTP failures into credit, retryable, or terminal. */
public final class ClaudeApiClassifier {

    private ClaudeApiClassifier() {}

    public static boolean isCreditExhausted(int httpStatus, String body) {
        if (httpStatus != 400 || body == null) return false;
        String lower = body.toLowerCase();
        return lower.contains("credit balance")
            || lower.contains("plans & billing")
            || lower.contains("plans and billing")
            || lower.contains("purchase credits");
    }

    public static boolean isRetryableHttp(int httpStatus) {
        return httpStatus == 429 || httpStatus == 529 || httpStatus >= 500;
    }
}
