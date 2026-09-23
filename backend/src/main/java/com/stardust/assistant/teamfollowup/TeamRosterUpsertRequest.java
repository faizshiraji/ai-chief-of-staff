package com.stardust.assistant.teamfollowup;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class TeamRosterUpsertRequest {
    private TeamGroupType groupType;
    private List<Long> contactIds = new ArrayList<>();
}
