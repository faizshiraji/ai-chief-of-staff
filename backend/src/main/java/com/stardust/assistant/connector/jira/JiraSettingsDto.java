package com.stardust.assistant.connector.jira;

import lombok.Data;

@Data
public class JiraSettingsDto {
    private String siteUrl;
    private String accountEmail;
    private String projectKeys;
    private String myAccountEmail;
    private int staleDays;
    private boolean enabled;
    private boolean apiTokenSet;
    private boolean connected;
    private String lastSyncAt;
    private String lastError;
}
