package com.stardust.assistant.actioncenter;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class ActionCenterDto {
    private List<ActionItemDto> needsDecisionToday;
    private List<ActionItemDto> waitingOnOthers;
    private List<ActionItemDto> dueReminders;
    private List<ActionItemDto> weekMeetings;
    private List<ActionItemDto> teamJiraFollowUps;
    private List<ActionItemDto> teamFollowUps;
    private Map<String, Integer> counts;
}
