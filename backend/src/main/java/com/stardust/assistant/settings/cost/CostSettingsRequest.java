package com.stardust.assistant.settings.cost;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CostSettingsRequest {
    private BigDecimal dailyLimitUsd;
    private BigDecimal monthlyLimitUsd;
    private Boolean alertEnabled;
    private Integer alertThresholdPct;
    private String enforceMode;
    private Boolean realtimeStarredOverride;
    private Boolean smartExtractEnabled;
}
