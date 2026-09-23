package com.stardust.assistant.task;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class BulkTaskRequest {
    private List<Long> taskIds = new ArrayList<>();
    private String feedbackType;
    private String feedbackReason;
    private String originalUrgency;
    private String correctedUrgency;

    TaskService.TaskActionFeedback toFeedback() {
        if (feedbackType == null || feedbackType.isBlank()) {
            return null;
        }
        TaskService.TaskActionFeedback feedback = new TaskService.TaskActionFeedback();
        feedback.setFeedbackType(feedbackType);
        feedback.setReason(feedbackReason);
        feedback.setOriginalUrgency(originalUrgency);
        feedback.setCorrectedUrgency(correctedUrgency);
        return feedback;
    }
}
