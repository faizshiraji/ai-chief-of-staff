package com.stardust.assistant.pipeline;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PipelineHealthEvaluatorTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 9, 23, 8, 0);

    @Test
    void alertsWhenWaIngestedButNoneAnalyzed() {
        PipelineHealthDto.Check check = byKey(evaluate(metrics(10, 0, now.minusHours(1), now.minusHours(1),
            false, "CLOSED", BigDecimal.ZERO, null)));
        assertEquals(PipelineHealthEvaluator.WA_INGEST_NO_ANALYZE, check.getKey());
        assertTrue(check.isAlert());
        assertFalse(check.isOk());
    }

    @Test
    void waAnalyzeOkWhenAnalysesExist() {
        PipelineHealthDto.Check check = byKey(evaluate(metrics(10, 3, now.minusHours(1), now.minusHours(1),
            false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.WA_INGEST_NO_ANALYZE);
        assertFalse(check.isAlert());
    }

    @Test
    void waStaleWhenLastIngestNullOrOld() {
        assertTrue(byKey(evaluate(metrics(0, 0, null, now.minusHours(1), false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.WA_INGEST_STALE).isAlert());
        assertTrue(byKey(evaluate(metrics(0, 0, now.minusHours(13), now.minusHours(1), false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.WA_INGEST_STALE).isAlert());
        assertFalse(byKey(evaluate(metrics(0, 0, now.minusHours(2), now.minusHours(1), false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.WA_INGEST_STALE).isAlert());
    }

    @Test
    void emailStaleAfter24Hours() {
        assertTrue(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(25), false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.EMAIL_INGEST_STALE).isAlert());
        assertFalse(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(3), false, "CLOSED", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.EMAIL_INGEST_STALE).isAlert());
    }

    @Test
    void circuitBreakerOpenAlerts() {
        assertTrue(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(1), true, "OPEN", BigDecimal.ZERO, null)),
            PipelineHealthEvaluator.CIRCUIT_BREAKER_OPEN).isAlert());
    }

    @Test
    void dailySpendAlertsOnlyWhenCapActiveAndReached() {
        assertFalse(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(1), false, "CLOSED", BigDecimal.TEN, null)),
            PipelineHealthEvaluator.DAILY_SPEND_OVER_CAP).isAlert());
        assertTrue(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(1), false, "CLOSED",
                new BigDecimal("5.00"), new BigDecimal("5.00"))),
            PipelineHealthEvaluator.DAILY_SPEND_OVER_CAP).isAlert());
        assertFalse(byKey(evaluate(metrics(0, 0, now.minusHours(1), now.minusHours(1), false, "CLOSED",
                new BigDecimal("1.00"), new BigDecimal("5.00"))),
            PipelineHealthEvaluator.DAILY_SPEND_OVER_CAP).isAlert());
    }

    private List<PipelineHealthDto.Check> evaluate(PipelineHealthMetrics metrics) {
        return PipelineHealthEvaluator.evaluate(metrics, 24, 12, 24, now);
    }

    private static PipelineHealthMetrics metrics(
        long waIngested, long waAnalyzed, LocalDateTime lastWa, LocalDateTime lastEmail,
        boolean breakerOpen, String breakerState, BigDecimal spend, BigDecimal budget
    ) {
        return new PipelineHealthMetrics(
            waIngested, waAnalyzed, lastWa, lastEmail, breakerOpen, breakerState, spend, budget);
    }

    private static PipelineHealthDto.Check byKey(List<PipelineHealthDto.Check> checks) {
        return checks.get(0);
    }

    private static PipelineHealthDto.Check byKey(List<PipelineHealthDto.Check> checks, String key) {
        return checks.stream().filter(c -> key.equals(c.getKey())).findFirst().orElseThrow();
    }
}
