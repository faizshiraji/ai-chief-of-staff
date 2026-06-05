package com.stardust.assistant.profile;

import lombok.Data;

@Data
public class UserPreferencesRequest {
    private String workingHoursStart;
    private String workingHoursEnd;
    private String timezone;
    private String escalationRules;
    private String departmentHandlers;
    private String standingInstructions;
    private String communicationStyle;
    private String internalEmailDomains;
}
