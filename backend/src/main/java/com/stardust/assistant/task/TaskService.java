package com.stardust.assistant.task;

import com.stardust.assistant.ai.AnalysisAttributionService;
import com.stardust.assistant.ai.FailedAnalysisGuard;
import com.stardust.assistant.calendar.CalendarAttendeeRequest;
import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarEventRequest;
import com.stardust.assistant.calendar.CalendarEventType;
import com.stardust.assistant.calendar.CalendarService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskService {

    private final TaskRepository taskRepository;
    private final ContactRepository contactRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarService calendarService;
    private final NotificationService notificationService;
    private final OutboundDraftService outboundDraftService;
    private final AuditService auditService;
    private final AiFeedbackService feedbackService;
    private final AnalysisAttributionService analysisAttributionService;
    private final TaskEnrichmentService taskEnrichmentService;

    @Transactional
    public Task createPendingTask(AiAnalysisResult analysis) {
        return createPendingTask(analysis, analysis.getOriginalMessage(), null, null, null);
    }

    @Transactional
    public Task createPendingTask(AiAnalysisResult analysis, IncomingMessage message, Contact sender,
                                 SenderIntelligenceService.SenderResolution resolution,
                                 String taskEligibilityReason) {
        if (FailedAnalysisGuard.shouldSkipTaskCreation(analysis)) {
            log.warn("Skipping task — failed or junk AI analysis (status={})",
                analysis != null ? analysis.getAnalysisStatus() : null);
            return null;
        }

        if (analysis.getRecordId() == null || message == null) {
            log.warn("Cannot create task without record id and original message");
            return null;
        }

        String source = normalizeSource(message.getSource());
        var existing = taskRepository.findByMessageRecordIdAndMessageSource(
            analysis.getRecordId(), source);
        if (existing.isPresent()) {
            Task prior = existing.get();
            if ("DISMISSED".equals(prior.getStatus()) || "COMPLETED".equals(prior.getStatus())) {
                log.info("Skipping task resurrection for {}:{} — already {}",
                    source, analysis.getRecordId(), prior.getStatus());
                return null;
            }
            return prior;
        }

        Task task = new Task();
        task.setMessageRecordId(analysis.getRecordId());
        task.setMessageSource(source);
        task.setTitle(analysisAttributionService.buildTaskTitle(message, sender, analysis));
        task.setSummary(analysis.getSummary());
        task.setSummaryBn(nullableFirstNonBlank(analysis.getSummaryBn(), analysis.getSummary()));
        task.setSuggestedAction(analysis.getSuggestedAction());
        task.setActionDetail(analysis.getActionDetail());
        task.setActionDetailBn(nullableFirstNonBlank(analysis.getActionDetailBn(), analysis.getActionDetail()));
        task.setSourceReceivedAt(message.getReceivedAt());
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
        List<Task> tasks = status == null || status.isBlank()
            ? taskRepository.findAllByOrderByCreatedAtDesc()
            : taskRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(Locale.ROOT));
        taskEnrichmentService.enrich(tasks);
        return tasks;
    }

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "createdAt", "sourceReceivedAt", "urgency", "sourceSenderName", "status", "title"
    );

    public TaskPageResponse listTasksPage(String status, String q, String urgency,
                                          String messageSource, int page, int size,
                                          String sortBy, String sortDir) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String statusFilter = normalizeStatusFilter(status);
        String query = normalizeQuery(q);
        String urgencyFilter = normalizeOptionalUpper(urgency);
        String sourceFilter = normalizeOptionalUpper(messageSource);
        Sort sort = resolveSort(sortBy, sortDir);

        Page<Task> result = taskRepository.searchFiltered(
            statusFilter,
            urgencyFilter,
            sourceFilter,
            query,
            PageRequest.of(safePage, safeSize, sort)
        );
        taskEnrichmentService.enrich(result.getContent());

        TaskPageResponse response = new TaskPageResponse();
        response.setItems(result.getContent());
        response.setTotalElements(result.getTotalElements());
        response.setTotalPages(result.getTotalPages());
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setCounts(buildStatusCounts());
        return response;
    }

    private Map<String, Long> buildStatusCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        long total = 0;
        for (Object[] row : taskRepository.countGroupByStatus()) {
            String status = (String) row[0];
            long count = (Long) row[1];
            counts.put(status, count);
            total += count;
        }
        counts.put("all", total);
        for (String status : List.of("PENDING", "APPROVED", "SENT", "DELIVERY_PENDING", "COMPLETED", "DISMISSED")) {
            counts.putIfAbsent(status, 0L);
        }
        return counts;
    }

    private static String normalizeStatusFilter(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return null;
        }
        return status.toUpperCase(Locale.ROOT);
    }

    private static String normalizeQuery(String q) {
        if (q == null || q.isBlank()) return null;
        return q.trim();
    }

    private static String normalizeOptionalUpper(String value) {
        if (value == null || value.isBlank() || "all".equalsIgnoreCase(value)) {
            return null;
        }
        return value.toUpperCase(Locale.ROOT);
    }

    private static Sort resolveSort(String sortBy, String sortDir) {
        String field = sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "sourceReceivedAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir)
            ? Sort.Direction.ASC
            : Sort.Direction.DESC;
        return Sort.by(direction, field);
    }

    public Task getTask(Long id) {
        Task task = taskRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
        taskEnrichmentService.enrich(List.of(task));
        return task;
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

    /**
     * Convert a pending task into a personal action: reminder, meeting, call, ask someone, or email.
     */
    @Transactional
    public ConvertTaskResult convertTask(Long id, ConvertTaskRequest request) {
        Task task = getTask(id);
        if (!"PENDING".equals(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Only pending tasks can be converted to a personal action");
        }
        if (request.getActionType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "actionType is required");
        }

        ConvertTaskResult result = new ConvertTaskResult();
        task.setActionType(request.getActionType().name());
        task.setConvertedAt(LocalDateTime.now());
        task.setStatus("APPROVED");
        task.setApprovedAt(LocalDateTime.now());
        task.setReminderSent(false);

        switch (request.getActionType()) {
            case DO_NOW -> {
                applyDoNow(task, request);
                result.setCalendarEvent(createDoNowCalendarEvent(task, request));
            }
            case MEETING -> result.setCalendarEvent(createCalendarForTask(task, request, false));
            case CALL -> result.setCalendarEvent(createCalendarForTask(task, request, true));
            case ASK -> {
                result.setDrafts(applyAsk(task, request));
                result.setCalendarEvent(createAskCalendarEvent(task, request));
            }
            case EMAIL -> {
                result.getDrafts().add(applyEmail(task, request));
                result.setCalendarEvent(createEmailCalendarEvent(task, request));
            }
        }

        result.setTask(taskRepository.save(task));
        auditService.log("TASK_CONVERTED", "user", "TASK", id,
            request.getActionType().name(), task.getTitle());
        log.info("Task #{} converted to {} action", id, request.getActionType());
        return result;
    }

    private void applyDoNow(Task task, ConvertTaskRequest request) {
        LocalDateTime reminderAt = request.getReminderAt();
        if (reminderAt == null) {
            reminderAt = task.getReminderAt() != null
                ? task.getReminderAt()
                : LocalDateTime.now().plusHours(1);
        }
        task.setReminderAt(reminderAt);
        String label = request.getReminderLabel();
        if (label == null || label.isBlank()) {
            label = task.getReminderLabel() != null && !task.getReminderLabel().isBlank()
                ? task.getReminderLabel()
                : "Take action";
        }
        task.setReminderLabel(label.trim());
    }

    private CalendarEvent createDoNowCalendarEvent(Task task, ConvertTaskRequest request) {
        LocalDateTime startAt = task.getReminderAt();
        return createPersonalCalendarEvent(
            task,
            firstNonBlank(task.getReminderLabel(), task.getSummaryBn(), task.getTitle()),
            firstNonBlank(request.getDescription(), task.getActionDetailBn(), task.getActionDetail()),
            CalendarEventType.TASK,
            startAt,
            startAt.plusMinutes(30),
            null,
            15,
            List.of()
        );
    }

    private CalendarEvent createAskCalendarEvent(Task task, ConvertTaskRequest request) {
        LocalDateTime startAt = resolveScheduledAt(request, 2);
        String delegateName = contactRepository.findById(request.getDelegateContactId())
            .map(Contact::getName)
            .orElse("contact");
        String title = "Ask " + delegateName;
        if (task.getTitle() != null && !task.getTitle().isBlank()) {
            title += " — " + task.getTitle().trim();
        }
        List<CalendarAttendeeRequest> attendees = List.of(delegateAttendee(request.getDelegateContactId()));
        CalendarEvent saved = createPersonalCalendarEvent(
            task,
            title,
            firstNonBlank(request.getDelegateMessage(), task.getDelegateMessage()),
            CalendarEventType.TASK,
            startAt,
            startAt.plusMinutes(30),
            null,
            request.getReminderMinutes() != null ? request.getReminderMinutes() : 15,
            attendees
        );
        setTaskReminderBefore(task, startAt, request.getReminderMinutes(), "জিজ্ঞাসার বার্তা পাঠান");
        return saved;
    }

    private CalendarEvent createEmailCalendarEvent(Task task, ConvertTaskRequest request) {
        LocalDateTime startAt = resolveScheduledAt(request, 2);
        String title = firstNonBlank(
            request.getDraftSubject() != null ? "Email: " + request.getDraftSubject() : null,
            task.getTitle() != null ? "Email: " + task.getTitle() : null,
            "Send email"
        );
        List<CalendarAttendeeRequest> attendees = task.getSourceContactId() != null
            ? List.of(delegateAttendee(task.getSourceContactId()))
            : List.of();
        CalendarEvent saved = createPersonalCalendarEvent(
            task,
            title,
            firstNonBlank(request.getDraftBody(), task.getActionDetailBn(), task.getActionDetail()),
            CalendarEventType.TASK,
            startAt,
            startAt.plusMinutes(30),
            null,
            request.getReminderMinutes() != null ? request.getReminderMinutes() : 15,
            attendees
        );
        setTaskReminderBefore(task, startAt, request.getReminderMinutes(), "ইমেইল পাঠান");
        return saved;
    }

    private CalendarEvent createCalendarForTask(Task task, ConvertTaskRequest request, boolean phoneCall) {
        if (request.getStartAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAt is required for meetings and calls");
        }
        String location = phoneCall
            ? firstNonBlank(request.getLocation(), "Phone call")
            : trimOrNull(request.getLocation());
        LocalDateTime endAt = request.getEndAt() != null
            ? request.getEndAt()
            : request.getStartAt().plusHours(1);
        int reminderMinutes = request.getReminderMinutes() != null ? request.getReminderMinutes() : 30;
        List<CalendarAttendeeRequest> attendees = request.getAttendees() != null
            ? request.getAttendees()
            : List.of();
        if (attendees.isEmpty() && task.getSourceContactId() != null) {
            attendees = List.of(delegateAttendee(task.getSourceContactId()));
        }
        CalendarEvent saved = createPersonalCalendarEvent(
            task,
            firstNonBlank(request.getCalendarTitle(), task.getTitle()),
            firstNonBlank(request.getDescription(), task.getActionDetail()),
            CalendarEventType.MEETING,
            request.getStartAt(),
            endAt,
            location,
            reminderMinutes,
            attendees
        );
        setTaskReminderBefore(task, request.getStartAt(), reminderMinutes,
            phoneCall ? "Call reminder" : "Meeting reminder");
        return saved;
    }

    private CalendarEvent createPersonalCalendarEvent(
            Task task,
            String title,
            String description,
            CalendarEventType eventType,
            LocalDateTime startAt,
            LocalDateTime endAt,
            String location,
            Integer reminderMinutes,
            List<CalendarAttendeeRequest> attendees) {
        if (startAt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAt is required");
        }
        LocalDateTime effectiveEnd = endAt != null ? endAt : startAt.plusMinutes(30);

        CalendarEvent event = new CalendarEvent();
        event.setTitle(title.trim());
        event.setDescription(trimOrNull(description));
        event.setLocation(trimOrNull(location));
        event.setStartAt(startAt);
        event.setEndAt(effectiveEnd);
        event.setEventType(eventType);
        event.setReminderMinutes(reminderMinutes != null ? reminderMinutes : 15);

        CalendarEventRequest calendarRequest = new CalendarEventRequest();
        calendarRequest.setAttendees(attendees != null ? attendees : List.of());
        calendarService.applyAttendees(event, calendarRequest);

        CalendarEvent saved = calendarEventRepository.save(event);
        task.setCalendarEventId(saved.getId());
        return saved;
    }

    private static CalendarAttendeeRequest delegateAttendee(Long contactId) {
        CalendarAttendeeRequest attendee = new CalendarAttendeeRequest();
        attendee.setContactId(contactId);
        attendee.setPriority(3);
        return attendee;
    }

    private static LocalDateTime resolveScheduledAt(ConvertTaskRequest request, int defaultHoursFromNow) {
        if (request.getStartAt() != null) {
            return request.getStartAt();
        }
        if (request.getReminderAt() != null) {
            return request.getReminderAt();
        }
        return LocalDateTime.now().plusHours(defaultHoursFromNow);
    }

    private static void setTaskReminderBefore(
            Task task, LocalDateTime eventStart, Integer minutesBefore, String label) {
        int minutes = minutesBefore != null && minutesBefore > 0 ? minutesBefore : 15;
        task.setReminderAt(eventStart.minusMinutes(minutes));
        task.setReminderLabel(label);
    }

    private List<OutboundDraft> applyAsk(Task task, ConvertTaskRequest request) {
        if (request.getDelegateContactId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "delegateContactId is required to ask someone");
        }
        task.setDelegateContactId(request.getDelegateContactId());
        String message = request.getDelegateMessage();
        if (message == null || message.isBlank()) {
            message = task.getDelegateMessage() != null && !task.getDelegateMessage().isBlank()
                ? task.getDelegateMessage()
                : "Could you help with: " + task.getTitle();
        }
        task.setDelegateMessage(message.trim());
        return outboundDraftService.createDelegationDrafts(task, List.of());
    }

    private OutboundDraft applyEmail(Task task, ConvertTaskRequest request) {
        return outboundDraftService.createTaskReplyDraft(
            task, request.getDraftBody(), request.getDraftSubject());
    }

    private static String firstNonBlank(String... values) {
        String value = nullableFirstNonBlank(values);
        return value != null ? value : "Untitled";
    }

    private static String nullableFirstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (value != null && !value.isBlank()) return value.trim();
        }
        return null;
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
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
