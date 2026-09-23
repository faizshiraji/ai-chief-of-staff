package com.stardust.assistant.register;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConvEmbeddingRepository extends JpaRepository<ConvEmbedding, Long> {
    Optional<ConvEmbedding> findByConvKey(String convKey);
}
