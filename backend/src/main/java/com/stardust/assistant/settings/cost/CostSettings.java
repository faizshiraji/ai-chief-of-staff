package com.stardust.assistant.settings.cost;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cost_settings")
@Data
public class CostSettings {

    @Id
    private Long id = 1L;

    private BigDecimal dailyLimitUsd;
    private BigDecimal monthlyLimitUsd;
    private boolean alertEnabled = true;
    private int alertThresholdPct = 80;
    private String enforceMode = "WARN";
    private boolean realtimeStarredOverride = true;
    private boolean smartExtractEnabled = true;
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
