package com.stardust.assistant.settings.claude;

import lombok.Data;

@Data
public class ClaudeSettingsRequest {
    private String apiKey;
    private String apiUrl;
    private String apiVersion;
    private String haikuModel;
    private String sonnetModel;
    private Integer sonnetPriorityThreshold;
    private Boolean enabled;
    private String registerModel;
}
