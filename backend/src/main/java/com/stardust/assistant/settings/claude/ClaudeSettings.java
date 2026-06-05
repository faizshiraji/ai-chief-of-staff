package com.stardust.assistant.settings.claude;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "claude_settings")
@Data
public class ClaudeSettings {

    @Id
    private Long id = 1L;

    private String apiKey;
    private String apiUrl = "https://api.anthropic.com/v1/messages";
    private String apiVersion = "2023-06-01";
    private String haikuModel = "claude-haiku-4-5";
    private String sonnetModel = "claude-sonnet-4-6";
    private int sonnetPriorityThreshold = 1;
    private boolean enabled = true;
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
