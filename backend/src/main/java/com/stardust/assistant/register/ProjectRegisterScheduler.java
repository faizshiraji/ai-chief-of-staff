package com.stardust.assistant.register;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectRegisterScheduler {

    private final ProjectRegisterService projectRegisterService;

    @Scheduled(
        cron = "${project.register.daily-cron:0 30 2 * * *}",
        zone = "${project.register.timezone:Asia/Dhaka}"
    )
    public void daily() {
        try {
            var result = projectRegisterService.runDaily();
            log.info("Project register daily: {}", result.get("message"));
        } catch (Exception e) {
            log.error("Project register daily failed: {}", e.getMessage());
        }
    }

    @Scheduled(
        cron = "${project.register.weekly-cron:0 0 4 * * SUN}",
        zone = "${project.register.timezone:Asia/Dhaka}"
    )
    public void weekly() {
        try {
            var result = projectRegisterService.runWeeklyConsolidation();
            log.info("Project register weekly: {}", result.get("message"));
        } catch (Exception e) {
            log.error("Project register weekly failed: {}", e.getMessage());
        }
    }
}
