package com.stardust.assistant.settings.claude;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class ClaudeRuntimeConfig {
    String apiKey;
    String apiUrl;
    String apiVersion;
    String haikuModel;
    String sonnetModel;
    int sonnetPriorityThreshold;
    boolean enabled;

    public boolean isConfigured() {
        return enabled && apiKey != null && !apiKey.isBlank() && !apiKey.contains("your-key");
    }
}
