package com.stardust.assistant.connector.jira;

import lombok.Data;

@Data
public class JiraSettingsRequest {
    private String siteUrl;
    private String accountEmail;
    private String apiToken;
    private String projectKeys;
    private String myAccountEmail;
    private Integer staleDays;
    private Boolean enabled;
}
