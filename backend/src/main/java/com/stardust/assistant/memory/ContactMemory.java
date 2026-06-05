package com.stardust.assistant.memory;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "contact_memories")
@Data
public class ContactMemory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long contactId;

    @Column(columnDefinition = "TEXT")
    private String relationshipBrief;

    @Column(columnDefinition = "TEXT")
    private String openCommitments;

    private String preferredTone;

    private String lastInteractionSummary;

    private LocalDateTime lastInteractionAt;

    private int messageCount;
    private int highUrgencyCount;
    private String lastUrgency;

    private String typicalTopics;

    private LocalDateTime briefRefreshedAt;
}
