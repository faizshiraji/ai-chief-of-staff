package com.stardust.assistant.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findByEventTypeOrderByCreatedAtDesc(String eventType, Pageable pageable);
    List<AuditEvent> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
