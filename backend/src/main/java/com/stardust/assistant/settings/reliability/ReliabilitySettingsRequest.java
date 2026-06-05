package com.stardust.assistant.settings.reliability;

import lombok.Data;

@Data
public class ReliabilitySettingsRequest {
    private Boolean pauseAi;
    private Boolean queueOnApiFailure;
    private Boolean exchangeAlertEnabled;
    private Integer exchangeStaleMinutes;
    private Boolean whatsappRetryEnabled;
}
