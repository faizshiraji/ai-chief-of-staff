package com.stardust.assistant.teamfollowup;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TeamFollowUpItemDto {
    private Long id;
    private Long contactId;
    private String contactName;
    private String contactRole;
    private TeamGroupType groupType;
    private String title;
    private String detail;
    private FollowUpActionType actionType;
    private FollowUpItemStatus status;
    private LocalDateTime dueAt;
    private Long calendarEventId;
    private int sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
