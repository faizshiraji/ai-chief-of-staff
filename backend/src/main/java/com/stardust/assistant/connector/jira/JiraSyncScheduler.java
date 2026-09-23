package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class JiraSyncScheduler {

    private final JiraSettingsService settingsService;
    private final JiraSyncService syncService;

    @Value("${jira.sync.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${jira.sync.cron:0 30 7 * * *}", zone = "${jira.sync.timezone:Asia/Dhaka}")
    public void syncDaily() {
        if (!enabled) return;
        if (settingsService.getActiveSettings() == null) return;
        try {
            JiraSyncService.SyncResult result = syncService.syncNow();
            log.info("Scheduled Jira sync: {} issues", result.synced());
        } catch (Exception e) {
            log.error("Scheduled Jira sync failed: {}", e.getMessage());
        }
    }
}
