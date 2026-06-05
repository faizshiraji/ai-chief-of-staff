package com.stardust.assistant.memory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ContactMemoryRefreshScheduler {

    private final ContactMemoryService contactMemoryService;

    @Value("${app.memory.refresh.enabled:true}")
    private boolean enabled;

    @Value("${app.memory.refresh.batch-size:25}")
    private int batchSize;

    /** Weekly Sunday 3 AM — rebuild relationship briefs from local DB (no API cost). */
    @Scheduled(cron = "${app.memory.refresh.cron:0 0 3 * * SUN}", zone = "${app.briefing.timezone:Asia/Dhaka}")
    public void refreshStaleBriefs() {
        if (!enabled) return;
        int refreshed = contactMemoryService.refreshStaleBriefs(batchSize);
        if (refreshed > 0) {
            log.info("Refreshed {} contact memory brief(s) from local DB", refreshed);
        }
    }
}
