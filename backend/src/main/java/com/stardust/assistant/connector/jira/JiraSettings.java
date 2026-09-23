package com.stardust.assistant.connector.jira;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "jira_settings")
@Data
public class JiraSettings {

    @Id
    private Long id = 1L;

    private String siteUrl;
    private String accountEmail;
    private String apiToken;
    private String projectKeys;
    private String myAccountEmail;
    private int staleDays = 3;
    private boolean enabled = false;
    private LocalDateTime lastSyncAt;
    private String lastError;
    private LocalDateTime updatedAt;

    public String normalizedSiteUrl() {
        if (siteUrl == null || siteUrl.isBlank()) return "";
        String url = siteUrl.trim();
        if (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }
}
