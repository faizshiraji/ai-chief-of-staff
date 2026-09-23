package com.stardust.assistant.teamfollowup;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TeamFollowUpItemRequest {
    private Long contactId;
    private TeamGroupType groupType;
    private String title;
    private String detail;
    private FollowUpActionType actionType;
    private LocalDateTime dueAt;
    private Integer sortOrder;
}
