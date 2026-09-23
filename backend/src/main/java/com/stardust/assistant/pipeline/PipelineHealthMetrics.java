package com.stardust.assistant.pipeline;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Snapshot of raw metrics used to evaluate pipeline health checks. */
public record PipelineHealthMetrics(
    long waIngestedWindow,
    long waAnalyzedOkWindow,
    LocalDateTime lastWaIngestedAt,
    LocalDateTime lastEmailIngestedAt,
    boolean breakerOpen,
    String breakerState,
    BigDecimal todaySpendUsd,
    BigDecimal dailyBudgetUsd
) {}
