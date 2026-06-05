package com.stardust.assistant.settings.reliability;

import lombok.Data;

@Data
public class ReliabilitySettingsDto {
    private boolean pauseAi;
    private boolean queueOnApiFailure;
    private boolean exchangeAlertEnabled;
    private int exchangeStaleMinutes;
    private boolean whatsappRetryEnabled;
}
