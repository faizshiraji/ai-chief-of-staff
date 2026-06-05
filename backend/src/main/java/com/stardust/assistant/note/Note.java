package com.stardust.assistant.note;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(name = "notes")
@Data
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long contactId;

    @Enumerated(EnumType.STRING)
    private MessageSource messageSource; // EMAIL / WHATSAPP

    private Long messageRecordId;

    private String title;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String content;

    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}

