package com.stardust.assistant.connector.exchange;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeCalendarConnector {

    private final ExchangeCalendarSyncService calendarSyncService;

    @Scheduled(fixedDelayString = "${exchange.calendar.sync.interval-ms:300000}")
    public void syncCalendar() {
        ExchangeCalendarSyncService.SyncResult result = calendarSyncService.syncNow();
        if (result.success() && result.synced() > 0) {
            log.info("Scheduled calendar sync: {}", result.message());
        } else if (!result.success()) {
            log.debug("Scheduled calendar sync skipped/failed: {}", result.message());
        }
    }
}
