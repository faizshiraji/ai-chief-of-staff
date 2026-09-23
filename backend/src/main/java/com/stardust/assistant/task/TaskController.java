package com.stardust.assistant.task;

import com.stardust.assistant.ai.JunkAnalysisCleanupService;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.draft.OutboundDraft;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
@Tag(name = "Tasks", description = "Task creation, approval, and reminders")
public class TaskController {

    private final TaskService taskService;
    private final TaskAttributionRepairService taskAttributionRepairService;
    private final JunkAnalysisCleanupService junkAnalysisCleanupService;
    private final TaskUpdateService taskUpdateService;

    @GetMapping
    @Operation(summary = "List tasks (paginated with search and filters)")
    public TaskPageResponse list(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String urgency,
        @RequestParam(required = false) String messageSource,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "sourceReceivedAt") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return taskService.listTasksPage(status, q, urgency, messageSource, page, size, sortBy, sortDir);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get task by id")
    public Task get(@PathVariable Long id) {
        return taskService.getTask(id);
    }

    @PostMapping
    @Operation(summary = "Create task from analysis")
    public Task create(@RequestBody Map<String, Object> body) {
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setSummary((String) body.get("summary"));
        analysis.setActionDetail((String) body.get("actionDetail"));
        analysis.setUrgency((String) body.get("urgency"));
        analysis.setDelegateContactId(body.get("delegateContactId") != null
            ? Long.valueOf(body.get("delegateContactId").toString()) : null);
        analysis.setDelegateMessage((String) body.get("delegateMessage"));
        analysis.setReminderLabel((String) body.get("reminderLabel"));
        if (body.get("reminderMinutes") != null) {
            analysis.setReminderMinutes(Integer.parseInt(body.get("reminderMinutes").toString()));
        }

        Long recordId = Long.valueOf(body.get("messageRecordId").toString());
        String source = (String) body.get("messageSource");
        return taskService.createFromMessage(recordId, source, analysis);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve task and prepare delegation drafts (does not send)")
    public Task approve(@PathVariable Long id, @RequestBody(required = false) ApproveTaskRequest body) {
        List<Long> extra = body != null && body.getAdditionalDelegateContactIds() != null
            ? body.getAdditionalDelegateContactIds() : List.of();
        TaskService.TaskActionFeedback feedback = body != null ? body.toFeedback() : null;
        return taskService.approveTask(id, extra, feedback);
    }

    @PostMapping("/{id}/send-delegation/{draftId}")
    @Operation(summary = "Manually send a delegation draft for this task")
    public OutboundDraft sendDelegation(@PathVariable Long id, @PathVariable Long draftId) {
        return taskService.sendDelegationDraft(id, draftId);
    }

    public static class ApproveTaskRequest {
        private List<Long> additionalDelegateContactIds;
        private String feedbackType;
        private String feedbackReason;
        private String correctedUrgency;

        public List<Long> getAdditionalDelegateContactIds() { return additionalDelegateContactIds; }
        public void setAdditionalDelegateContactIds(List<Long> ids) { this.additionalDelegateContactIds = ids; }
        public String getFeedbackType() { return feedbackType; }
        public void setFeedbackType(String feedbackType) { this.feedbackType = feedbackType; }
        public String getFeedbackReason() { return feedbackReason; }
        public void setFeedbackReason(String feedbackReason) { this.feedbackReason = feedbackReason; }
        public String getCorrectedUrgency() { return correctedUrgency; }
        public void setCorrectedUrgency(String correctedUrgency) { this.correctedUrgency = correctedUrgency; }

        TaskService.TaskActionFeedback toFeedback() {
            if (feedbackType == null || feedbackType.isBlank()) return null;
            TaskService.TaskActionFeedback f = new TaskService.TaskActionFeedback();
            f.setFeedbackType(feedbackType);
            f.setReason(feedbackReason);
            f.setCorrectedUrgency(correctedUrgency);
            return f;
        }
    }

    @PostMapping("/{id}/dismiss")
    @Operation(summary = "Dismiss task")
    public Task dismiss(@PathVariable Long id, @RequestBody(required = false) DismissTaskRequest body) {
        TaskService.TaskActionFeedback feedback = body != null ? body.toFeedback() : null;
        return taskService.dismissTask(id, feedback);
    }

    public static class DismissTaskRequest {
        private String feedbackType;
        private String feedbackReason;
        private String originalUrgency;
        private String correctedUrgency;

        public String getFeedbackType() { return feedbackType; }
        public void setFeedbackType(String feedbackType) { this.feedbackType = feedbackType; }
        public String getFeedbackReason() { return feedbackReason; }
        public void setFeedbackReason(String feedbackReason) { this.feedbackReason = feedbackReason; }
        public String getOriginalUrgency() { return originalUrgency; }
        public void setOriginalUrgency(String originalUrgency) { this.originalUrgency = originalUrgency; }
        public String getCorrectedUrgency() { return correctedUrgency; }
        public void setCorrectedUrgency(String correctedUrgency) { this.correctedUrgency = correctedUrgency; }

        TaskService.TaskActionFeedback toFeedback() {
            if (feedbackType == null || feedbackType.isBlank()) return null;
            TaskService.TaskActionFeedback f = new TaskService.TaskActionFeedback();
            f.setFeedbackType(feedbackType);
            f.setReason(feedbackReason);
            f.setOriginalUrgency(originalUrgency);
            f.setCorrectedUrgency(correctedUrgency);
            return f;
        }
    }

    @PostMapping("/repair-attribution")
    @Operation(summary = "Fix misattributed task titles and rebuild decision traces from source messages")
    public Map<String, Object> repairAttribution() {
        return taskAttributionRepairService.repairAll();
    }

    @PostMapping("/cleanup-api-errors")
    @Operation(summary = "Dismiss junk tasks and clear Claude API error text from tasks and messages")
    public Map<String, Object> cleanupApiErrors() {
        return junkAnalysisCleanupService.cleanupAll();
    }

    @GetMapping("/{id}/updates")
    @Operation(summary = "List work-log updates for a task")
    public List<TaskUpdate> listUpdates(@PathVariable Long id) {
        return taskUpdateService.listUpdates(id);
    }

    @PostMapping("/{id}/updates")
    @Operation(summary = "Add a comment or result update to a task")
    public TaskUpdate addUpdate(@PathVariable Long id, @RequestBody TaskUpdateRequest request) {
        return taskUpdateService.addUpdate(id, request);
    }

    @PostMapping("/{id}/complete")
    @Operation(summary = "Mark task complete")
    public Task complete(@PathVariable Long id, @RequestBody(required = false) CompleteTaskRequest body) {
        if (body != null && body.getOutcome() != null && !body.getOutcome().isBlank()) {
            return taskUpdateService.completeWithOutcome(id, body);
        }
        return taskService.completeTask(id);
    }

    @PostMapping("/{id}/follow-up")
    @Operation(summary = "Create a new pending follow-up task linked to this one")
    public Task createFollowUp(@PathVariable Long id, @RequestBody FollowUpTaskRequest request) {
        return taskUpdateService.createFollowUp(id, request);
    }

    @PostMapping("/{id}/convert")
    @Operation(summary = "Convert pending task to a personal action (reminder, meeting, call, ask, email)")
    public ConvertTaskResult convert(@PathVariable Long id, @RequestBody ConvertTaskRequest request) {
        return taskService.convertTask(id, request);
    }

    @PostMapping("/bulk/dismiss")
    @Operation(summary = "Dismiss multiple tasks")
    public BulkTaskResult bulkDismiss(@RequestBody BulkTaskRequest request) {
        BulkTaskResult result = new BulkTaskResult();
        List<Long> ids = normalizeTaskIds(request.getTaskIds());
        result.setRequested(ids.size());
        TaskService.TaskActionFeedback feedback = request.toFeedback();
        for (Long id : ids) {
            try {
                taskService.dismissTask(id, feedback);
                result.getSucceededIds().add(id);
                result.setSucceeded(result.getSucceeded() + 1);
            } catch (Exception e) {
                BulkTaskResult.BulkTaskFailure failure = new BulkTaskResult.BulkTaskFailure();
                failure.setTaskId(id);
                failure.setReason(e.getMessage() != null ? e.getMessage() : "Dismiss failed");
                result.getFailures().add(failure);
                result.setFailed(result.getFailed() + 1);
            }
        }
        return result;
    }

    @PostMapping("/bulk/complete")
    @Operation(summary = "Mark multiple tasks complete")
    public BulkTaskResult bulkComplete(@RequestBody BulkTaskRequest request) {
        BulkTaskResult result = new BulkTaskResult();
        List<Long> ids = normalizeTaskIds(request.getTaskIds());
        result.setRequested(ids.size());
        for (Long id : ids) {
            try {
                taskService.completeTask(id);
                result.getSucceededIds().add(id);
                result.setSucceeded(result.getSucceeded() + 1);
            } catch (Exception e) {
                BulkTaskResult.BulkTaskFailure failure = new BulkTaskResult.BulkTaskFailure();
                failure.setTaskId(id);
                failure.setReason(e.getMessage() != null ? e.getMessage() : "Complete failed");
                result.getFailures().add(failure);
                result.setFailed(result.getFailed() + 1);
            }
        }
        return result;
    }

    private static List<Long> normalizeTaskIds(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return List.of();
        }
        return taskIds.stream().filter(id -> id != null && id > 0).distinct().toList();
    }
}
