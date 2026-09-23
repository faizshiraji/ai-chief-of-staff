package com.stardust.assistant.pipeline;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure evaluation of the five pipeline health checks (no I/O). */
public final class PipelineHealthEvaluator {

    public static final String WA_INGEST_NO_ANALYZE = "wa_ingest_no_analyze";
    public static final String WA_INGEST_STALE = "wa_ingest_stale";
    public static final String EMAIL_INGEST_STALE = "email_ingest_stale";
    public static final String CIRCUIT_BREAKER_OPEN = "circuit_breaker_open";
    public static final String DAILY_SPEND_OVER_CAP = "daily_spend_over_cap";

    private PipelineHealthEvaluator() {}

    public static List<PipelineHealthDto.Check> evaluate(
        PipelineHealthMetrics metrics,
        int waAnalyzeWindowHours,
        int waStaleHours,
        int emailStaleHours,
        LocalDateTime now
    ) {
        List<PipelineHealthDto.Check> checks = new ArrayList<>();
        checks.add(waIngestNoAnalyze(metrics, waAnalyzeWindowHours));
        checks.add(waIngestStale(metrics, waStaleHours, now));
        checks.add(emailIngestStale(metrics, emailStaleHours, now));
        checks.add(circuitBreaker(metrics));
        checks.add(dailySpend(metrics));
        return checks;
    }

    private static PipelineHealthDto.Check waIngestNoAnalyze(PipelineHealthMetrics m, int windowHours) {
        boolean alert = m.waIngestedWindow() > 0 && m.waAnalyzedOkWindow() == 0;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("waIngested24h", m.waIngestedWindow());
        values.put("waAnalyzedOk24h", m.waAnalyzedOkWindow());
        values.put("windowHours", windowHours);
        return check(WA_INGEST_NO_ANALYZE, "WhatsApp analysis (" + windowHours + "h)", !alert, alert, values);
    }

    private static PipelineHealthDto.Check waIngestStale(PipelineHealthMetrics m, int staleHours, LocalDateTime now) {
        Double ageHours = ageHours(m.lastWaIngestedAt(), now);
        boolean alert = ageHours == null || ageHours >= staleHours;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("lastWaIngestedAt", m.lastWaIngestedAt());
        values.put("staleHours", staleHours);
        values.put("ageHours", ageHours);
        return check(WA_INGEST_STALE, "WhatsApp ingestion freshness", !alert, alert, values);
    }

    private static PipelineHealthDto.Check emailIngestStale(PipelineHealthMetrics m, int staleHours, LocalDateTime now) {
        Double ageHours = ageHours(m.lastEmailIngestedAt(), now);
        boolean alert = ageHours == null || ageHours >= staleHours;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("lastEmailIngestedAt", m.lastEmailIngestedAt());
        values.put("staleHours", staleHours);
        values.put("ageHours", ageHours);
        return check(EMAIL_INGEST_STALE, "Email ingestion freshness", !alert, alert, values);
    }

    private static PipelineHealthDto.Check circuitBreaker(PipelineHealthMetrics m) {
        boolean alert = m.breakerOpen();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("state", m.breakerState() != null ? m.breakerState() : "UNKNOWN");
        return check(CIRCUIT_BREAKER_OPEN, "Claude circuit breaker", !alert, alert, values);
    }

    private static PipelineHealthDto.Check dailySpend(PipelineHealthMetrics m) {
        BigDecimal budget = m.dailyBudgetUsd();
        boolean capActive = budget != null && budget.signum() > 0;
        BigDecimal spend = m.todaySpendUsd() != null ? m.todaySpendUsd() : BigDecimal.ZERO;
        boolean alert = capActive && spend.compareTo(budget) >= 0;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("todaySpendUsd", spend);
        values.put("dailyBudgetUsd", budget);
        values.put("capActive", capActive);
        return check(DAILY_SPEND_OVER_CAP, "Daily spend vs budget", !alert, alert, values);
    }

    private static PipelineHealthDto.Check check(
        String key, String label, boolean ok, boolean alert, Map<String, Object> values
    ) {
        PipelineHealthDto.Check c = new PipelineHealthDto.Check();
        c.setKey(key);
        c.setLabel(label);
        c.setOk(ok);
        c.setAlert(alert);
        c.setValues(values);
        return c;
    }

    static Double ageHours(LocalDateTime then, LocalDateTime now) {
        if (then == null || now == null) return null;
        long minutes = Duration.between(then, now).toMinutes();
        if (minutes < 0) minutes = 0;
        return BigDecimal.valueOf(minutes)
            .divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP)
            .doubleValue();
    }
}
