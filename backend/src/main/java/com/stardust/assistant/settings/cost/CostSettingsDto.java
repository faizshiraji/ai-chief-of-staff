package com.stardust.assistant.settings.cost;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CostSettingsDto {
    private BigDecimal dailyLimitUsd;
    private BigDecimal monthlyLimitUsd;
    private boolean alertEnabled;
    private int alertThresholdPct;
    private String enforceMode;
    private boolean realtimeStarredOverride;
    private boolean smartExtractEnabled;
}
