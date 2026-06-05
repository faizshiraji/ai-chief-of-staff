package com.stardust.assistant.settings.reliability;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "reliability_settings")
@Data
public class ReliabilitySettings {

    @Id
    private Long id = 1L;

    private boolean pauseAi;
    private boolean queueOnApiFailure = true;
    private boolean exchangeAlertEnabled = true;
    private int exchangeStaleMinutes = 5;
    private boolean whatsappRetryEnabled = true;
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
