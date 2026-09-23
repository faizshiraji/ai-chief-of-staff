package com.stardust.assistant.register;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "conv_digest",
    uniqueConstraints = @UniqueConstraint(name = "uk_conv_digest_key", columnNames = "conv_key")
)
@Data
public class ConvDigest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String convKey;

    @Column(nullable = false, length = 1)
    private String channel;

    @Column(length = 512)
    private String subjectNorm;

    private LocalDateTime firstAt;
    private LocalDateTime lastAt;

    @Column(nullable = false)
    private int msgCount;

    @Column(length = 255)
    private String people;

    @Column(length = 600)
    private String digest;

    @Column(length = 80)
    private String projectHint;

    private Integer hintConf;
    private LocalDateTime labeledAt;
    private LocalDateTime updatedAt;
}
