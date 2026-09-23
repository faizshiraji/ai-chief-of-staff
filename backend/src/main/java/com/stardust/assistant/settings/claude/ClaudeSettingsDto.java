package com.stardust.assistant.settings.claude;

import lombok.Data;

@Data
public class ClaudeSettingsDto {
    private boolean apiKeySet;
    private String apiUrl;
    private String apiVersion;
    private String haikuModel;
    private String sonnetModel;
    private int sonnetPriorityThreshold;
    private boolean enabled;
    private boolean configured;
    private String registerModel;
}
