package com.stardust.assistant.settings.fcm;

import lombok.Data;

@Data
public class FcmSettingsDto {
    private boolean enabled;
    private boolean serviceAccountSet;
    private String webApiKey;
    private String projectId;
    private String messagingSenderId;
    private String appId;
    private String vapidPublicKey;
    private boolean configured;
    private boolean available;
    private int registeredDevices;
}
