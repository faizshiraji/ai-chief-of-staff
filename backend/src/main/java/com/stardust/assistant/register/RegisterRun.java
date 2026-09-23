package com.stardust.assistant.register;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "register_runs")
@Data
public class RegisterRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String runType;

    @Column(nullable = false)
    private LocalDateTime runAt;

    @Column(length = 64)
    private String model;

    private int inputTokens;
    private int outputTokens;

    @Column(precision = 12, scale = 6)
    private BigDecimal costUsd;
}
