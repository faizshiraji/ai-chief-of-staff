package com.stardust.assistant.task;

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

    @GetMapping
    @Operation(summary = "List tasks")
    public List<Task> list(@RequestParam(required = false) String status) {
        return taskService.listTasks(status);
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

    @PostMapping("/{id}/complete")
    @Operation(summary = "Mark task complete")
    public Task complete(@PathVariable Long id) {
        return taskService.completeTask(id);
    }
}
