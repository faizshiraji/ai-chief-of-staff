package com.stardust.assistant.feedback;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_feedback")
@Data
public class AiFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long messageRecordId;
    private String messageSource;
    private Long taskId;

    @Column(nullable = false, length = 32)
    private String feedbackType;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String reason;

    private String originalUrgency;
    private String correctedUrgency;

    @Column(length = 32)
    private String targetType;

    private Long targetId;

    @Column(length = 64)
    private String field;

    @Column(length = 512)
    private String oldValue;

    @Column(length = 512)
    private String newValue;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
