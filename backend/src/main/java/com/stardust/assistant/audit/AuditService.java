package com.stardust.assistant.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEventRepository repository;

    @Transactional
    public AuditEvent log(String eventType, String actor, String entityType, Long entityId,
                          String summary, String detail) {
        AuditEvent event = new AuditEvent();
        event.setEventType(eventType);
        event.setActor(actor != null ? actor : "system");
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setSummary(summary);
        event.setDetail(detail);
        return repository.save(event);
    }

    @Transactional
    public AuditEvent log(String eventType, String entityType, Long entityId, String summary) {
        return log(eventType, "system", entityType, entityId, summary, null);
    }

    @Transactional
    public AuditEvent log(String eventType, String entityType, Long entityId, String summary, String detail) {
        return log(eventType, "system", entityType, entityId, summary, detail);
    }

    public List<AuditEvent> list(String eventType, int limit) {
        int safe = Math.max(1, Math.min(limit, 500));
        PageRequest page = PageRequest.of(0, safe);
        if (eventType != null && !eventType.isBlank()) {
            return repository.findByEventTypeOrderByCreatedAtDesc(eventType.trim().toUpperCase(), page);
        }
        return repository.findAllByOrderByCreatedAtDesc(page);
    }
}
