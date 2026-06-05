package com.stardust.assistant.settings.fcm;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "fcm_settings")
@Data
public class FcmSettings {

    @Id
    private Long id = 1L;

    private boolean enabled;
    @Column(columnDefinition = "TEXT")
    private String serviceAccountJson;
    private String webApiKey;
    private String projectId;
    private String messagingSenderId;
    private String appId;
    private String vapidPublicKey;
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
