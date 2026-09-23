package com.stardust.assistant.feedback;

import com.stardust.assistant.audit.AuditService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AiFeedbackService {

    private final AiFeedbackRepository repository;
    private final AuditService auditService;

    @Transactional
    public AiFeedback submit(FeedbackRequest request) {
        if (request.getFeedbackType() == null || request.getFeedbackType().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "feedbackType is required");
        }

        AiFeedback feedback = new AiFeedback();
        feedback.setMessageRecordId(request.getMessageRecordId());
        feedback.setMessageSource(request.getMessageSource());
        feedback.setTaskId(request.getTaskId());
        feedback.setFeedbackType(request.getFeedbackType().trim().toUpperCase());
        feedback.setReason(request.getReason());
        feedback.setOriginalUrgency(request.getOriginalUrgency());
        feedback.setCorrectedUrgency(request.getCorrectedUrgency());
        feedback.setTargetType(request.getTargetType());
        feedback.setTargetId(request.getTargetId());
        feedback.setField(request.getField());
        feedback.setOldValue(request.getOldValue());
        feedback.setNewValue(request.getNewValue());

        AiFeedback saved = repository.save(feedback);
        auditService.log("AI_FEEDBACK", "user", entityType(request), entityId(request),
            "Feedback: " + saved.getFeedbackType(),
            saved.getReason());
        return saved;
    }

    @Transactional
    public AiFeedback recordFieldChange(
        String feedbackType,
        String targetType,
        Long targetId,
        String field,
        String oldValue,
        String newValue,
        Long messageRecordId,
        String messageSource
    ) {
        FeedbackRequest req = new FeedbackRequest();
        req.setFeedbackType(feedbackType);
        req.setTargetType(targetType);
        req.setTargetId(targetId);
        req.setField(field);
        req.setOldValue(oldValue);
        req.setNewValue(newValue);
        req.setMessageRecordId(messageRecordId);
        req.setMessageSource(messageSource);
        if ("urgency".equalsIgnoreCase(field)) {
            req.setOriginalUrgency(oldValue);
            req.setCorrectedUrgency(newValue);
        }
        return submit(req);
    }

    private static String entityType(FeedbackRequest request) {
        if (request.getTargetType() != null) return request.getTargetType();
        if (request.getTaskId() != null) return "TASK";
        if (request.getMessageRecordId() != null) return "MESSAGE";
        return null;
    }

    private static Long entityId(FeedbackRequest request) {
        if (request.getTargetId() != null) return request.getTargetId();
        if (request.getTaskId() != null) return request.getTaskId();
        return request.getMessageRecordId();
    }

    @Data
    public static class FeedbackRequest {
        private Long messageRecordId;
        private String messageSource;
        private Long taskId;
        private String feedbackType;
        private String reason;
        private String originalUrgency;
        private String correctedUrgency;
        private String targetType;
        private Long targetId;
        private String field;
        private String oldValue;
        private String newValue;
    }
}
