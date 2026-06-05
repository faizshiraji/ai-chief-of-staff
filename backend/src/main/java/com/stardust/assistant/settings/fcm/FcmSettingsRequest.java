package com.stardust.assistant.settings.fcm;

import lombok.Data;

@Data
public class FcmSettingsRequest {
    private Boolean enabled;
    private String serviceAccountJson;
    private String webApiKey;
    private String projectId;
    private String messagingSenderId;
    private String appId;
    private String vapidPublicKey;
}
