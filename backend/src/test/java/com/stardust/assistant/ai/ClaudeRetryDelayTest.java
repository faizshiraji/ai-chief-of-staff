package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeRetryDelayTest {

    @Test
    void honoursRetryAfterSeconds() {
        assertEquals(2_000L, ClaudeRetryDelay.millis(1, "2", 0));
    }

    @Test
    void fallsBackToExponentialWhenHeaderMissing() {
        assertEquals(500L, ClaudeRetryDelay.millis(1, null, 0));
        assertEquals(1_000L, ClaudeRetryDelay.millis(2, " ", 0));
        assertEquals(2_000L, ClaudeRetryDelay.millis(3, "not-a-number", 0));
    }
}
