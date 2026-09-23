package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DeferredAnalysisUpsertTest {

    @Test
    void createsNewQueuedRow() {
        LocalDateTime now = LocalDateTime.of(2026, 9, 23, 8, 0);
        DeferredAnalysis row = DeferredAnalysisUpsert.prepare(
            Optional.empty(), 42L, "EMAIL", "{\"rawId\":\"x\"}", now);

        assertNull(row.getId());
        assertEquals(42L, row.getMessageRecordId());
        assertEquals("EMAIL", row.getMessageSource());
        assertEquals("QUEUED", row.getStatus());
        assertEquals("{\"rawId\":\"x\"}", row.getPayloadJson());
        assertEquals(now, row.getCreatedAt());
        assertNull(row.getBatchId());
        assertNull(row.getProcessedAt());
    }

    @Test
    void requeuesExistingProcessedRowWithoutChangingCreatedAt() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        DeferredAnalysis existing = new DeferredAnalysis();
        existing.setId(99L);
        existing.setMessageRecordId(7L);
        existing.setMessageSource("EMAIL");
        existing.setPayloadJson("old");
        existing.setStatus("PROCESSED");
        existing.setBatchId("batch-1");
        existing.setCreatedAt(created);
        existing.setProcessedAt(LocalDateTime.of(2026, 1, 2, 0, 0));

        LocalDateTime now = LocalDateTime.of(2026, 9, 23, 8, 0);
        DeferredAnalysis row = DeferredAnalysisUpsert.prepare(
            Optional.of(existing), 7L, "EMAIL", "new-payload", now);

        assertSame(existing, row);
        assertEquals(99L, row.getId());
        assertEquals("QUEUED", row.getStatus());
        assertEquals("new-payload", row.getPayloadJson());
        assertEquals(created, row.getCreatedAt());
        assertNull(row.getBatchId());
        assertNull(row.getProcessedAt());
    }
}
