package com.stardust.assistant.ai;

import com.stardust.assistant.dto.AiAnalysisResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FailedAnalysisGuardTest {

    @Test
    void detectsRateLimitJsonAsJunk() {
        String json = "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"This request would exceed your organization's rate limit\"}}";
        assertTrue(FailedAnalysisGuard.isJunkText(json));
    }

    @Test
    void extractsHumanMessageFromErrorJson() {
        String json = "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"Rate limited\"}}";
        assertEquals("Rate limited", FailedAnalysisGuard.extractApiErrorMessage(json));
    }

    @Test
    void skipsTaskForApiErrorStatus() {
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setAnalysisStatus("API_ERROR_429");
        analysis.setSuggestedAction("TASK");
        analysis.setUrgency("HIGH");
        assertTrue(FailedAnalysisGuard.shouldSkipTaskCreation(analysis));
    }
}
