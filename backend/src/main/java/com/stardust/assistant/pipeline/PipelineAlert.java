package com.stardust.assistant.pipeline;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "pipeline_alerts",
    uniqueConstraints = @UniqueConstraint(name = "uk_pipeline_alert_key", columnNames = "alert_key")
)
@Data
public class PipelineAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String alertKey;

    @Column(nullable = false)
    private LocalDateTime lastSentAt;

    @Column(length = 16)
    private String lastStatus;

    @Column(length = 500)
    private String lastDetail;

    private LocalDateTime updatedAt;
}
