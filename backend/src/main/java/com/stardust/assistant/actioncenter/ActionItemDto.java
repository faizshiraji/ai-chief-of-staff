package com.stardust.assistant.actioncenter;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ActionItemDto {
    private String type;
    private Long id;
    private String title;
    private String subtitle;
    private String urgency;
    private String status;
    private String route;
    private LocalDateTime timestamp;
    private Long contactId;
    private String personName;
    private String actionType;
    private String groupType;
}
