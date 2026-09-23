package com.stardust.assistant.task;

import lombok.Data;

@Data
public class FollowUpTaskRequest {
    private String title;
    private String content;
    private String urgency;
}
