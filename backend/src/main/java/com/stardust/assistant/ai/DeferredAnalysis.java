package com.stardust.assistant.ai;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "deferred_analysis",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_deferred_message",
        columnNames = {"message_record_id", "message_source"}
    )
)
@Data
public class DeferredAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long messageRecordId;

    @Column(nullable = false)
    private String messageSource;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payloadJson;

    @Column(nullable = false)
    private String status = "QUEUED";

    private String batchId;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime processedAt;
}
