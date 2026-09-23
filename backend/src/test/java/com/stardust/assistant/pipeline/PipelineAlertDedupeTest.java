package com.stardust.assistant.pipeline;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PipelineAlertDedupeTest {

    @Test
    void allowsFirstSend() {
        assertTrue(PipelineAlertDedupe.maySend(Optional.empty(), LocalDateTime.now(), 6));
    }

    @Test
    void suppressesWithinWindow() {
        PipelineAlert existing = new PipelineAlert();
        existing.setLastSentAt(LocalDateTime.of(2026, 9, 23, 2, 0));
        LocalDateTime now = LocalDateTime.of(2026, 9, 23, 5, 0);
        assertFalse(PipelineAlertDedupe.maySend(Optional.of(existing), now, 6));
    }

    @Test
    void allowsAfterWindow() {
        PipelineAlert existing = new PipelineAlert();
        existing.setLastSentAt(LocalDateTime.of(2026, 9, 23, 1, 0));
        LocalDateTime now = LocalDateTime.of(2026, 9, 23, 8, 0);
        assertTrue(PipelineAlertDedupe.maySend(Optional.of(existing), now, 6));
    }
}
