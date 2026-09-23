package com.stardust.assistant.pipeline;

import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.ai.ClaudeCircuitBreaker;
import com.stardust.assistant.cost.CostTrackingService;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineHealthService {

    private final WhatsAppMessageRepository whatsAppRepository;
    private final EmailMessageRepository emailRepository;
    private final ClaudeCircuitBreaker circuitBreaker;
    private final CostTrackingService costTrackingService;
    private final ClaudeSettingsService claudeSettingsService;
    private final PipelineAlertRepository alertRepository;
    private final NotificationService notificationService;

    @Value("${pipeline.health.enabled:true}")
    private boolean enabled;

    @Value("${pipeline.health.timezone:Asia/Dhaka}")
    private String timezone;

    @Value("${pipeline.health.dedupe-hours:6}")
    private int dedupeHours;

    @Value("${pipeline.health.wa-analyze-window-hours:24}")
    private int waAnalyzeWindowHours;

    @Value("${pipeline.health.wa-stale-hours:12}")
    private int waStaleHours;

    @Value("${pipeline.health.email-stale-hours:24}")
    private int emailStaleHours;

    public boolean isEnabled() {
        return enabled;
    }

    public PipelineHealthDto getHealth() {
        LocalDateTime now = LocalDateTime.now();
        List<PipelineHealthDto.Check> checks = evaluate(now);
        Map<String, LocalDateTime> lastSent = alertRepository.findAll().stream()
            .collect(Collectors.toMap(PipelineAlert::getAlertKey, PipelineAlert::getLastSentAt, (a, b) -> a));
        for (PipelineHealthDto.Check check : checks) {
            check.setLastAlertSentAt(lastSent.get(check.getKey()));
        }
        PipelineHealthDto dto = new PipelineHealthDto();
        dto.setCheckedAt(now);
        dto.setTimezone(timezone);
        dto.setEnabled(enabled);
        dto.setChecks(checks);
        dto.setOverallOk(checks.stream().allMatch(PipelineHealthDto.Check::isOk));
        return dto;
    }

    @Transactional
    public void runScheduledCheck() {
        if (!enabled) {
            log.info("Pipeline health monitor skipped — disabled");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<PipelineHealthDto.Check> checks = evaluate(now);
        for (PipelineHealthDto.Check check : checks) {
            if (!check.isAlert()) continue;
            var existing = alertRepository.findByAlertKey(check.getKey());
            if (!PipelineAlertDedupe.maySend(existing, now, dedupeHours)) {
                log.debug("Pipeline alert {} suppressed by {}h dedupe", check.getKey(), dedupeHours);
                continue;
            }
            String detail = formatDetail(check);
            notificationService.sendPipelineAlert("Pipeline: " + check.getLabel(), detail);
            PipelineAlert row = existing.orElseGet(PipelineAlert::new);
            row.setAlertKey(check.getKey());
            row.setLastSentAt(now);
            row.setLastStatus("FIRING");
            row.setLastDetail(truncate(detail, 500));
            row.setUpdatedAt(now);
            alertRepository.save(row);
            log.warn("Pipeline alert fired — {} — {}", check.getKey(), detail);
        }
    }

    private List<PipelineHealthDto.Check> evaluate(LocalDateTime now) {
        LocalDateTime windowStart = now.minusHours(Math.max(1, waAnalyzeWindowHours));
        long waIngested = whatsAppRepository.countIngestedBetween(windowStart, now);
        long waAnalyzedOk = whatsAppRepository.countByAnalysisStatusBetween(
            AnalysisStatus.ANALYZED, windowStart, now);
        PipelineHealthMetrics metrics = new PipelineHealthMetrics(
            waIngested,
            waAnalyzedOk,
            whatsAppRepository.findLatestIngestedAt().orElse(null),
            emailRepository.findLatestIngestedAt().orElse(null),
            circuitBreaker.isOpen(),
            circuitBreaker.state().name(),
            costTrackingService.todaySpend(),
            claudeSettingsService.getOrCreate().getDailyBudgetUsd()
        );
        return PipelineHealthEvaluator.evaluate(
            metrics, waAnalyzeWindowHours, waStaleHours, emailStaleHours, now);
    }

    private static String formatDetail(PipelineHealthDto.Check check) {
        return check.getLabel() + " — " + check.getValues();
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
