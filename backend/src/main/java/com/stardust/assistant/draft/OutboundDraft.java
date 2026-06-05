package com.stardust.assistant.draft;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "outbound_drafts")
@Data
public class OutboundDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private DraftType draftType;

    private Long messageRecordId;
    private String messageSource;
    private Long taskId;
    private Long calendarEventId;

    private Long recipientContactId;
    private String recipientName;
    private String recipientPhone;
    private String recipientEmail;

    @Enumerated(EnumType.STRING)
    private DraftChannel channel = DraftChannel.WHATSAPP;

    private String subject;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String body;

    @Column(columnDefinition = "TEXT")
    private String contextBundle;

    @Enumerated(EnumType.STRING)
    private DraftStatus status = DraftStatus.DRAFT;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime sentAt;
    private String sentBy = "manual";
    private String lastError;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
