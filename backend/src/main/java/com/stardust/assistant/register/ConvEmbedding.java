package com.stardust.assistant.register;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "conv_embeddings")
@Data
public class ConvEmbedding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 128)
    private String convKey;

    @Column(length = 40)
    private String modelVersion;

    private Integer dims;

    @Lob
    @Column(columnDefinition = "BLOB")
    private byte[] embedding;

    private LocalDateTime updatedAt = LocalDateTime.now();
}
