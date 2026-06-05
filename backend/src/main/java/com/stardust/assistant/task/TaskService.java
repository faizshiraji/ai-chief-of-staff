package com.stardust.assistant.task;

import com.stardust.assistant.ai.AnalysisAttributionService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.draft.DraftStatus;
import com.stardust.assistant.draft.OutboundDraft;
import com.stardust.assistant.draft.OutboundDraftService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.feedback.AiFeedbackService;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskService {

    private final TaskRepository taskRepository;
    private final ContactRepository contactRepository;
    private final NotificationService notificationService;
    private final OutboundDraftService outboundDraftService;
    private final AuditService auditService;
    private final AiFeedbackService feedbackService;
    private final AnalysisAttributionService analysisAttributionService;

    @Transactional
    public Task createPendingTask(AiAnalysisResult analysis) {
        return createPendingTask(analysis, analysis.getOriginalMessage(), null, null, null);
    }

    @Transactional
    public Task createPendingTask(AiAnalysisResult analysis, IncomingMessage message, Contact sender,
                                 SenderIntelligenceService.SenderResolution resolution,
                                 String taskEligibilityReason) {
        if (analysis.getRecordId() == null || message == null) {
            log.warn("Cannot create task without record id and original message");
            return null;
        }

        String source = normalizeSource(message.getSource());
        var existing = taskRepository.findByMessageRecordIdAndMessageSource(
            analysis.getRecordId(), source);
        if (existing.isPresent()) {
            return existing.get();
        }

        Task task = new Task();
        task.setMessageRecordId(analysis.getRecordId());
        task.setMessageSource(source);
        task.setTitle(analysisAttributionService.buildTaskTitle(message, sender, analysis));
        task.setActionDetail(analysis.getActionDetail());
        task.setUrgency(analysis.getUrgency());
        task.setStatus("PENDING");
        task.setDelegateContactId(analysis.getDelegateContactId());
        task.setDelegateMessage(analysis.getDelegateMessage());
        task.setReminderLabel(analysis.getReminderLabel());
        if (analysis.getReminderMinutes() > 0) {
            task.setReminderAt(LocalDateTime.now().plusMinutes(analysis.getReminderMinutes()));
        }
        task.setSourceContactId(sender != null ? sender.getId() : analysis.getContactId());
        task.setSourceSenderName(analysis.getSourceSenderName());
        task.setSourceSenderIdentifier(analysis.getSourceSenderIdentifier());
        task.setSenderMatchReason(resolution != null ? resolution.matchReason() : analysis.getSenderMatchReason());
        task.setDecisionRationale(analysis.getDecisionRationale());
        task.setCreatedAt(LocalDateTime.now());

        Task saved = taskRepository.save(task);
        log.info("Pending task #{} created for message {}:{} from {}",
            saved.getId(), source, analysis.getRecordId(), task.getSourceSenderName());
        return saved;
    }

    @Transactional
    public Task createFromMessage(Long messageRecordId, String messageSource, AiAnalysisResult analysis) {
        analysis.setRecordId(messageRecordId);
        if (analysis.getOriginalMessage() != null) {
            analysis.getOriginalMessage().setSource(messageSource);
        }
        return createPendingTask(analysis);
    }

    public List<Task> listTasks(String status) {
        if (status == null || status.isBlank()) {
            return taskRepository.findAllByOrderByCreatedAtDesc();
        }
        return taskRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(Locale.ROOT));
    }

    public Task getTask(Long id) {
        return taskRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }

    /**
     * Approve prepares delegation drafts only — never sends automatically.
     */
    @Transactional
    public Task approveTask(Long id, List<Long> additionalDelegateContactIds, TaskActionFeedback feedback) {
        Task task = getTask(id);
        if ("APPROVED".equals(task.getStatus()) || "SENT".equals(task.getStatus())) {
            return task;
        }

        task.setStatus("APPROVED");
        task.setApprovedAt(LocalDateTime.now());

        if (task.getDelegateContactId() == null) {
            resolveDelegateByTags(task);
        }

        List<OutboundDraft> drafts = outboundDraftService.createDelegationDrafts(task, additionalDelegateContactIds);
        log.info("Task #{} approved — {} delegation draft(s) prepared (not sent)", id, drafts.size());

        auditService.log("TASK_APPROVED", "user", "TASK", id,
            "Prepared " + drafts.size() + " delegation draft(s)", task.getTitle());
        submitFeedback(task, feedback);

        return taskRepository.save(task);
    }

    @Transactional
    public Task approveTask(Long id) {
        return approveTask(id, List.of(), null);
    }

    @Transactional
    public Task approveTask(Long id, List<Long> additionalDelegateContactIds) {
        return approveTask(id, additionalDelegateContactIds, null);
    }

    /**
     * Manual send for a specific delegation draft linked to this task.
     */
    @Transactional
    public OutboundDraft sendDelegationDraft(Long taskId, Long draftId) {
        Task task = getTask(taskId);
        OutboundDraft draft = outboundDraftService.sendDraftManual(draftId);
        if (draft.getTaskId() != null && draft.getTaskId().equals(taskId)) {
            if (draft.getStatus() == DraftStatus.SENT) {
                task.setStatus("SENT");
                auditService.log("DELEGATION_SENT", "user", "TASK", taskId,
                    "Draft #" + draftId + " sent manually", draft.getRecipientName());
            } else if (draft.getStatus() == DraftStatus.FAILED) {
                task.setStatus("DELIVERY_PENDING");
                auditService.log("DELIVERY_FAILED", "TASK", taskId,
                    "Draft #" + draftId + " failed", draft.getLastError());
            }
            taskRepository.save(task);
        }
        return draft;
    }

    @Transactional
    public Task dismissTask(Long id, TaskActionFeedback feedback) {
        Task task = getTask(id);
        task.setStatus("DISMISSED");
        auditService.log("TASK_DISMISSED", "user", "TASK", id, "Task dismissed", task.getTitle());
        submitFeedback(task, feedback);
        return taskRepository.save(task);
    }

    @Transactional
    public Task dismissTask(Long id) {
        return dismissTask(id, null);
    }

    @Transactional
    public Task completeTask(Long id) {
        Task task = getTask(id);
        task.setStatus("COMPLETED");
        task.setCompletedAt(LocalDateTime.now());
        auditService.log("TASK_COMPLETED", "user", "TASK", id, "Task completed", task.getTitle());
        return taskRepository.save(task);
    }

    @Transactional
    public void processDueReminders() {
        List<Task> due = taskRepository.findByReminderAtBeforeAndReminderSentFalseAndStatusIn(
            LocalDateTime.now(), Arrays.asList("APPROVED", "SENT", "PENDING"));

        for (Task task : due) {
            String label = task.getReminderLabel() != null ? task.getReminderLabel() : "Task reminder";
            notificationService.sendReminderNotification(task.getTitle(), label);
            task.setReminderSent(true);
            taskRepository.save(task);
            auditService.log("REMINDER_FIRED", "TASK", task.getId(),
                "Reminder: " + label, task.getTitle());
            log.info("Reminder notification for task #{} (no outbound message sent)", task.getId());
        }
    }

    private void submitFeedback(Task task, TaskActionFeedback feedback) {
        if (feedback == null || feedback.getFeedbackType() == null || feedback.getFeedbackType().isBlank()) {
            return;
        }
        AiFeedbackService.FeedbackRequest request = new AiFeedbackService.FeedbackRequest();
        request.setTaskId(task.getId());
        request.setMessageRecordId(task.getMessageRecordId());
        request.setMessageSource(task.getMessageSource());
        request.setFeedbackType(feedback.getFeedbackType());
        request.setReason(feedback.getReason());
        request.setOriginalUrgency(feedback.getOriginalUrgency() != null
            ? feedback.getOriginalUrgency() : task.getUrgency());
        request.setCorrectedUrgency(feedback.getCorrectedUrgency());
        feedbackService.submit(request);
    }

    @lombok.Data
    public static class TaskActionFeedback {
        private String feedbackType;
        private String reason;
        private String originalUrgency;
        private String correctedUrgency;
    }

    private void resolveDelegateByTags(Task task) {
        if (task.getActionDetail() == null) return;

        String detail = task.getActionDetail().toLowerCase(Locale.ROOT);
        List<Contact> contacts = contactRepository.findByActiveTrue();

        for (Contact contact : contacts) {
            if (contact.getTags() == null) continue;
            for (String tag : contact.getTags().split(",")) {
                String trimmed = tag.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty() && detail.contains(trimmed)) {
                    task.setDelegateContactId(contact.getId());
                    if (task.getDelegateMessage() == null || task.getDelegateMessage().isBlank()) {
                        task.setDelegateMessage("Please handle: " + task.getTitle());
                    }
                    log.info("Tag fallback matched delegate {} for task #{}", contact.getName(), task.getId());
                    return;
                }
            }
        }
    }

    private String normalizeSource(String source) {
        if (source == null) return "EMAIL";
        return "whatsapp".equalsIgnoreCase(source) ? "WHATSAPP" : "EMAIL";
    }
}
