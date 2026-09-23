package com.stardust.assistant.teamfollowup;

import lombok.Data;

@Data
public class TeamRosterMemberDto {
    private Long id;
    private Long contactId;
    private String contactName;
    private String contactRole;
    private TeamGroupType groupType;
    private int sortOrder;
    private boolean active;
}
