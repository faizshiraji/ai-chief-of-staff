package com.stardust.assistant.task;

import lombok.Data;

@Data
public class TaskUpdateRequest {
    private TaskUpdateType updateType;
    private String content;
}
