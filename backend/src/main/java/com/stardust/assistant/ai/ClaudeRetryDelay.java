package com.stardust.assistant.ai;

/** Retry-After (seconds) or exponential backoff with caller-supplied jitter. */
public final class ClaudeRetryDelay {

    private static final long CAP_MS = 30_000L;

    private ClaudeRetryDelay() {}

    public static long millis(int attempt, String retryAfterHeader, long jitterMs) {
        if (retryAfterHeader != null && !retryAfterHeader.isBlank()) {
            try {
                long seconds = Long.parseLong(retryAfterHeader.trim());
                if (seconds > 0) {
                    return Math.min(seconds * 1000L, 60_000L);
                }
            } catch (NumberFormatException ignored) {
                // fall through to exponential
            }
        }
        int exp = Math.max(0, attempt - 1);
        long base = 500L * (1L << Math.min(exp, 6));
        long jitter = Math.max(0L, jitterMs);
        return Math.min(base + jitter, CAP_MS);
    }
}
