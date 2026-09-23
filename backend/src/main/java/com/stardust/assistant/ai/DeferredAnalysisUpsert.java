package com.stardust.assistant.ai;

import java.time.LocalDateTime;
import java.util.Optional;

/** Builds or refreshes a deferred_analysis row for UNIQUE (message_record_id, message_source). */
public final class DeferredAnalysisUpsert {

    private DeferredAnalysisUpsert() {}

    public static DeferredAnalysis prepare(
        Optional<DeferredAnalysis> existing,
        Long messageRecordId,
        String messageSource,
        String payloadJson,
        LocalDateTime now
    ) {
        boolean isNew = existing.isEmpty();
        DeferredAnalysis record = existing.orElseGet(DeferredAnalysis::new);
        record.setMessageRecordId(messageRecordId);
        record.setMessageSource(messageSource);
        record.setPayloadJson(payloadJson);
        record.setStatus("QUEUED");
        record.setBatchId(null);
        record.setProcessedAt(null);
        if (isNew) {
            record.setCreatedAt(now);
        }
        return record;
    }
}
