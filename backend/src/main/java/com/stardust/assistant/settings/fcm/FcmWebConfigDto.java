package com.stardust.assistant.settings.fcm;

import lombok.Data;

@Data
public class FcmWebConfigDto {
    private boolean enabled;
    private String apiKey;
    private String projectId;
    private String messagingSenderId;
    private String appId;
    private String vapidKey;
}
