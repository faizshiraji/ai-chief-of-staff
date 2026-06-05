package com.stardust.assistant.briefing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class MorningBriefingScheduler {

    private final MorningBriefingService morningBriefingService;

    @Value("${app.briefing.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.briefing.cron:0 0 8 * * *}", zone = "${app.briefing.timezone:Asia/Dhaka}")
    public void sendDailyBriefing() {
        if (!enabled) return;
        try {
            morningBriefingService.sendBriefing();
        } catch (Exception e) {
            log.error("Morning briefing failed: {}", e.getMessage());
        }
    }
}
