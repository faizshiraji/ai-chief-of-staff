package com.stardust.assistant.pipeline;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PipelineHealthScheduler {

    private final PipelineHealthService pipelineHealthService;

    @Scheduled(
        cron = "${pipeline.health.cron:0 0 * * * *}",
        zone = "${pipeline.health.timezone:Asia/Dhaka}"
    )
    public void hourlyCheck() {
        try {
            pipelineHealthService.runScheduledCheck();
        } catch (Exception e) {
            log.error("Pipeline health check failed: {}", e.getMessage());
        }
    }
}
