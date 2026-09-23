package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeApiClassifierTest {

    @Test
    void creditBalance400IsExhausted() {
        String body = "{\"type\":\"error\",\"error\":{\"message\":\"Your credit balance is too low to access the Anthropic API.\"}}";
        assertTrue(ClaudeApiClassifier.isCreditExhausted(400, body));
    }

    @Test
    void other400IsTerminal() {
        assertFalse(ClaudeApiClassifier.isCreditExhausted(400, "{\"type\":\"error\",\"error\":{\"message\":\"invalid model\"}}"));
        assertFalse(ClaudeApiClassifier.isRetryableHttp(400));
        assertEquals("API_ERROR_400", AnalysisStatus.apiError(400));
    }

    @Test
    void rateLimitAndServerErrorsAreRetryable() {
        assertTrue(ClaudeApiClassifier.isRetryableHttp(429));
        assertTrue(ClaudeApiClassifier.isRetryableHttp(529));
        assertTrue(ClaudeApiClassifier.isRetryableHttp(500));
        assertFalse(ClaudeApiClassifier.isRetryableHttp(401));
    }

    @Test
    void pendingRetryIsRetryableAndNotATerminalApiError() {
        assertTrue(AnalysisStatus.isRetryable(AnalysisStatus.PENDING_RETRY));
        assertTrue(AnalysisStatus.isFailed(AnalysisStatus.PENDING_RETRY));
        assertTrue(AnalysisStatus.isApiError("API_ERROR_429"));
        assertFalse(AnalysisStatus.isApiError(AnalysisStatus.PENDING_RETRY));
    }
}
