package com.stardust.assistant.intelligence;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "unknown_senders")
@Data
public class UnknownSender {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String source;
    private String identifier;
    private String displayName;

    private String sampleSubject;

    @Column(columnDefinition = "TEXT")
    private String sampleBody;

    private Long suggestedContactId;
    private BigDecimal matchConfidence;
    private String matchReason;

    private String status = "PENDING";
    private Long messageRecordId;

    private LocalDateTime createdAt;
    private LocalDateTime classifiedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
