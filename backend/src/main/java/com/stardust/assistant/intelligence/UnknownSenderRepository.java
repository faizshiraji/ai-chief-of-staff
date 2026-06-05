package com.stardust.assistant.intelligence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnknownSenderRepository extends JpaRepository<UnknownSender, Long> {
    List<UnknownSender> findByStatusOrderByCreatedAtDesc(String status);
    Optional<UnknownSender> findBySourceAndIdentifier(String source, String identifier);
}
