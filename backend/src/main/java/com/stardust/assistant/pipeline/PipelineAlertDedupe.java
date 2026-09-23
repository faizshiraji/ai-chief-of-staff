package com.stardust.assistant.pipeline;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/** Decides whether an alert_key may send FCM again. */
public final class PipelineAlertDedupe {

    private PipelineAlertDedupe() {}

    public static boolean maySend(Optional<PipelineAlert> existing, LocalDateTime now, int dedupeHours) {
        if (existing.isEmpty() || existing.get().getLastSentAt() == null) {
            return true;
        }
        long hours = Math.max(1, dedupeHours);
        return Duration.between(existing.get().getLastSentAt(), now).toHours() >= hours;
    }
}
