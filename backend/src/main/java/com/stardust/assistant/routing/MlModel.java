package com.stardust.assistant.routing;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "ml_models")
@Data
public class MlModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String version;

    @Column(nullable = false, length = 32)
    private String task;

    private LocalDateTime trainedAt;
    private Integer trainRows;
    private Integer testRows;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String metricsJson;

    @Column(nullable = false)
    private boolean active = false;
}
