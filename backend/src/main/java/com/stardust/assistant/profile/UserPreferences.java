package com.stardust.assistant.profile;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_preferences")
@Data
public class UserPreferences {

    @Id
    private Long id = 1L;

    private String workingHoursStart = "09:00";
    private String workingHoursEnd = "18:00";
    private String timezone = "Asia/Dhaka";

    @Column(columnDefinition = "TEXT")
    private String escalationRules;

    @Column(columnDefinition = "TEXT")
    private String departmentHandlers;

    @Column(columnDefinition = "TEXT")
    private String standingInstructions;

    private String communicationStyle = "professional";

    /** Comma-separated domains treated as internal colleagues */
    private String internalEmailDomains = "stardusttelecom.com,cg-bd.com";

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
