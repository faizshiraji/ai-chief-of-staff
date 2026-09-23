package com.stardust.assistant.task;

import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.note.MessageSource;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskUpdateService {

    private final TaskRepository taskRepository;
    private final TaskUpdateRepository taskUpdateRepository;
    private final NoteRepository noteRepository;
    private final AuditService auditService;
    private final AppCacheService appCacheService;

    public List<TaskUpdate> listUpdates(Long taskId) {
        ensureTaskExists(taskId);
        return taskUpdateRepository.findByTaskIdOrderByCreatedAtDesc(taskId);
    }

    @Transactional
    public TaskUpdate addUpdate(Long taskId, TaskUpdateRequest request) {
        Task task = ensureTaskExists(taskId);
        if (request == null || request.getContent() == null || request.getContent().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content is required");
        }
        TaskUpdateType type = request.getUpdateType() != null ? request.getUpdateType() : TaskUpdateType.COMMENT;
        TaskUpdate saved = persistUpdate(taskId, type, request.getContent().trim(), null);
        if (type == TaskUpdateType.RESULT) {
            task.setOutcomeSummary(request.getContent().trim());
            taskRepository.save(task);
        }
        saveLinkedNote(task, noteTitle(type, taskId), request.getContent().trim());
        auditService.log("TASK_UPDATE", "user", "TASK", taskId, type.name(), truncate(request.getContent(), 120));
        return saved;
    }

    @Transactional
    public Task completeWithOutcome(Long taskId, CompleteTaskRequest request) {
        Task task = ensureTaskExists(taskId);
        task.setStatus("COMPLETED");
        task.setCompletedAt(LocalDateTime.now());
        if (request != null && request.getOutcome() != null && !request.getOutcome().isBlank()) {
            String outcome = request.getOutcome().trim();
            task.setOutcomeSummary(outcome);
            persistUpdate(taskId, TaskUpdateType.COMPLETED, outcome, null);
            saveLinkedNote(task, "Task completed", outcome);
        }
        auditService.log("TASK_COMPLETED", "user", "TASK", taskId, "Task completed", task.getTitle());
        return taskRepository.save(task);
    }

    @Transactional
    public Task createFollowUp(Long parentId, FollowUpTaskRequest request) {
        Task parent = ensureTaskExists(parentId);
        if (request == null || request.getContent() == null || request.getContent().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content is required");
        }

        Task followUp = new Task();
        followUp.setParentTaskId(parentId);
        followUp.setMessageRecordId(parent.getMessageRecordId());
        followUp.setMessageSource(parent.getMessageSource());
        followUp.setSourceContactId(parent.getSourceContactId());
        followUp.setSourceSenderName(parent.getSourceSenderName());
        followUp.setSourceSenderIdentifier(parent.getSourceSenderIdentifier());
        followUp.setSenderMatchReason(parent.getSenderMatchReason());
        followUp.setTitle(request.getTitle() != null && !request.getTitle().isBlank()
            ? request.getTitle().trim()
            : "Follow-up: " + (parent.getTitle() != null ? parent.getTitle() : "Task #" + parentId));
        followUp.setSummary(request.getContent().trim());
        followUp.setSummaryBn(request.getContent().trim());
        followUp.setUrgency(request.getUrgency() != null && !request.getUrgency().isBlank()
            ? request.getUrgency().trim().toUpperCase()
            : parent.getUrgency());
        followUp.setSuggestedAction("TASK");
        followUp.setStatus("PENDING");
        followUp.setCreatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(followUp);

        persistUpdate(parentId, TaskUpdateType.FOLLOW_UP, request.getContent().trim(), saved.getId());
        saveLinkedNote(parent, "Follow-up task created", request.getContent().trim());
        auditService.log("TASK_FOLLOW_UP", "user", "TASK", parentId,
            "Created follow-up #" + saved.getId(), saved.getTitle());
        return saved;
    }

    private TaskUpdate persistUpdate(Long taskId, TaskUpdateType type, String content, Long relatedTaskId) {
        TaskUpdate update = new TaskUpdate();
        update.setTaskId(taskId);
        update.setUpdateType(type);
        update.setContent(content);
        update.setRelatedTaskId(relatedTaskId);
        return taskUpdateRepository.save(update);
    }

    private void saveLinkedNote(Task task, String title, String content) {
        if (content == null || content.isBlank()) {
            return;
        }
        Note note = new Note();
        note.setContactId(task.getSourceContactId());
        if (task.getMessageRecordId() != null && task.getMessageSource() != null) {
            note.setMessageSource("WHATSAPP".equalsIgnoreCase(task.getMessageSource())
                ? MessageSource.WHATSAPP
                : MessageSource.EMAIL);
            note.setMessageRecordId(task.getMessageRecordId());
        }
        note.setTitle(title);
        note.setContent(content);
        noteRepository.save(note);
        if (task.getSourceContactId() != null) {
            appCacheService.evict("memory:brief:" + task.getSourceContactId());
            appCacheService.evictPrefix("context:dynamic:" + task.getSourceContactId());
        }
    }

    private Task ensureTaskExists(Long taskId) {
        return taskRepository.findById(taskId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }

    private static String noteTitle(TaskUpdateType type, Long taskId) {
        return switch (type) {
            case RESULT -> "Task result #" + taskId;
            case COMPLETED -> "Task completed";
            case FOLLOW_UP -> "Follow-up created";
            default -> "Task update #" + taskId;
        };
    }

    private static String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }
}
