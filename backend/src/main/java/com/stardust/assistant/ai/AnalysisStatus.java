package com.stardust.assistant.ai;

import java.util.Locale;
import java.util.Set;

/** Single source of analysis_status strings (column is VARCHAR, not ENUM). */
public final class AnalysisStatus {

    public static final String PENDING = "PENDING";
    public static final String PENDING_DEFERRED = "PENDING_DEFERRED";
    public static final String PENDING_RETRY = "PENDING_RETRY";
    public static final String ANALYZED = "ANALYZED";
    public static final String AI_PAUSED = "AI_PAUSED";
    public static final String API_KEY_MISSING = "API_KEY_MISSING";
    public static final String COST_LIMIT = "COST_LIMIT";
    public static final String BILLING_BLOCKED = "BILLING_BLOCKED";
    public static final String API_ERROR = "API_ERROR";
    public static final String PARSE_ERROR = "PARSE_ERROR";
    public static final String FALLBACK = "FALLBACK";
    public static final String SKIPPED_EMPTY = "SKIPPED_EMPTY";
    public static final String SKIPPED_BACKLOG = "SKIPPED_BACKLOG";

    private static final Set<String> FAILED = Set.of(
        API_ERROR, PARSE_ERROR, FALLBACK, AI_PAUSED, COST_LIMIT, API_KEY_MISSING, BILLING_BLOCKED, SKIPPED_EMPTY
    );

    private static final Set<String> REPROCESS = Set.of(
        PENDING, PENDING_DEFERRED, PENDING_RETRY, API_ERROR, API_KEY_MISSING, COST_LIMIT,
        AI_PAUSED, PARSE_ERROR, FALLBACK, BILLING_BLOCKED
    );

    private AnalysisStatus() {}

    public static String apiError(int httpStatus) {
        return API_ERROR + "_" + httpStatus;
    }

    public static boolean isApiError(String status) {
        if (status == null) return false;
        String upper = status.toUpperCase(Locale.ROOT);
        return API_ERROR.equals(upper) || upper.startsWith(API_ERROR + "_");
    }

    public static boolean isRetryable(String status) {
        return PENDING_RETRY.equals(status);
    }

    public static boolean isFailed(String status) {
        if (status == null || status.isBlank()) return false;
        String upper = status.toUpperCase(Locale.ROOT);
        if (FAILED.contains(upper)) return true;
        if (PENDING_RETRY.equals(upper)) return true;
        return upper.startsWith(API_ERROR + "_");
    }

    public static boolean isReprocessCandidate(String status) {
        if (status == null) return false;
        String upper = status.toUpperCase(Locale.ROOT);
        if (SKIPPED_BACKLOG.equals(upper) || SKIPPED_EMPTY.equals(upper)) return false;
        if (REPROCESS.contains(upper)) return true;
        return upper.startsWith(API_ERROR + "_");
    }

    /** True when status matches a requeue filter entry (exact or API_ERROR prefix). */
    public static boolean matchesStatusFilter(String status, java.util.Collection<String> filters) {
        if (status == null || filters == null || filters.isEmpty()) return false;
        String upper = status.toUpperCase(Locale.ROOT);
        for (String raw : filters) {
            if (raw == null || raw.isBlank()) continue;
            String filter = raw.trim().toUpperCase(Locale.ROOT);
            if (filter.equals(upper)) return true;
            if (API_ERROR.equals(filter) && isApiError(upper)) return true;
        }
        return false;
    }

    public static boolean isMarkableBacklog(String status) {
        if (status == null || status.isBlank()) return false;
        String upper = status.toUpperCase(Locale.ROOT);
        if (SKIPPED_BACKLOG.equals(upper) || ANALYZED.equals(upper)
            || PENDING.equals(upper) || PENDING_DEFERRED.equals(upper)) {
            return false;
        }
        return isFailed(upper);
    }
}
