package com.stardust.assistant.cost;

import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.settings.cost.CostSettings;
import com.stardust.assistant.settings.cost.CostSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CostTrackingService {

    private final CostSettingsRepository costSettingsRepository;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AppCacheService cache;

    public CostSettings getSettings() {
        return costSettingsRepository.findById(1L).orElseGet(() -> {
            CostSettings s = new CostSettings();
            s.setId(1L);
            return costSettingsRepository.save(s);
        });
    }

    public BigDecimal todaySpend() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = LocalDate.now().atTime(LocalTime.MAX);
        return sumBetween(start, end);
    }

    public BigDecimal monthSpend() {
        YearMonth ym = YearMonth.now();
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(LocalTime.MAX);
        return sumBetween(start, end);
    }

    public long todayCallCount() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = LocalDate.now().atTime(LocalTime.MAX);
        return emailRepository.countAnalyzedBetween(start, end)
            + whatsAppRepository.countAnalyzedBetween(start, end);
    }

    public CostCheckResult checkBeforeApiCall() {
        CostSettings settings = getSettings();
        BigDecimal daily = todaySpend();
        BigDecimal monthly = monthSpend();

        CostCheckResult result = new CostCheckResult();
        result.setDailySpendUsd(daily);
        result.setMonthlySpendUsd(monthly);
        result.setDailyLimitUsd(settings.getDailyLimitUsd());
        result.setMonthlyLimitUsd(settings.getMonthlyLimitUsd());
        result.setEnforceMode(settings.getEnforceMode());

        boolean dailyOver = isOverLimit(daily, settings.getDailyLimitUsd());
        boolean monthlyOver = isOverLimit(monthly, settings.getMonthlyLimitUsd());
        result.setDailyLimitExceeded(dailyOver);
        result.setMonthlyLimitExceeded(monthlyOver);

        String mode = settings.getEnforceMode() != null ? settings.getEnforceMode().toUpperCase() : "WARN";
        if ("BLOCK".equals(mode) && (dailyOver || monthlyOver)) {
            result.setAllowed(false);
            result.setReason("Cost limit exceeded — API call blocked");
        } else if ("DEFER".equals(mode) && (dailyOver || monthlyOver)) {
            result.setAllowed(false);
            result.setDefer(true);
            result.setReason("Cost limit exceeded — message queued for batch");
        } else {
            result.setAllowed(true);
        }

        maybeSendAlerts(settings, daily, monthly);
        return result;
    }

    public Map<String, Object> stats() {
        CostSettings settings = getSettings();
        BigDecimal daily = todaySpend();
        BigDecimal monthly = monthSpend();
        long calls = todayCallCount();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("todayCalls", calls);
        body.put("todayCostUsd", daily);
        body.put("monthCostUsd", monthly);
        body.put("dailyLimitUsd", settings.getDailyLimitUsd());
        body.put("monthlyLimitUsd", settings.getMonthlyLimitUsd());
        body.put("dailyPct", pct(daily, settings.getDailyLimitUsd()));
        body.put("monthlyPct", pct(monthly, settings.getMonthlyLimitUsd()));
        body.put("enforceMode", settings.getEnforceMode());
        body.put("alertEnabled", settings.isAlertEnabled());
        body.put("alertThresholdPct", settings.getAlertThresholdPct());
        body.put("dailyLimitExceeded", isOverLimit(daily, settings.getDailyLimitUsd()));
        body.put("monthlyLimitExceeded", isOverLimit(monthly, settings.getMonthlyLimitUsd()));
        body.put("monthlyEstUsd", daily.multiply(BigDecimal.valueOf(30)).setScale(4, RoundingMode.HALF_UP));
        return body;
    }

    @Transactional
    public void recordSpendAlert(String period, int pct, BigDecimal spend, BigDecimal limit) {
        auditService.log("COST_ALERT", "COST", 1L,
            period + " cost at " + pct + "% ($" + spend + " / $" + limit + ")");
    }

    private void maybeSendAlerts(CostSettings settings, BigDecimal daily, BigDecimal monthly) {
        if (!settings.isAlertEnabled()) return;
        int threshold = Math.max(1, Math.min(settings.getAlertThresholdPct(), 100));

        checkPeriodAlert("daily", daily, settings.getDailyLimitUsd(), threshold);
        checkPeriodAlert("monthly", monthly, settings.getMonthlyLimitUsd(), threshold);
    }

    private void checkPeriodAlert(String period, BigDecimal spend, BigDecimal limit, int threshold) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) return;
        int pct = spend.multiply(BigDecimal.valueOf(100))
            .divide(limit, 0, RoundingMode.HALF_UP).intValue();

        if (pct < threshold && pct < 100) return;

        String cacheKey = "cost:alert:" + period + ":" + LocalDate.now() + ":" + pct / 10;
        if (cache.get(cacheKey).isPresent()) return;

        String title = "AI cost alert: " + period;
        String body = String.format("%s spend at %d%% ($%s / $%s limit)",
            period, pct, spend.setScale(4, RoundingMode.HALF_UP), limit);
        notificationService.sendCostAlert(title, body);
        recordSpendAlert(period, pct, spend, limit);
        cache.put(cacheKey, "1", Duration.ofHours(1));
    }

    private BigDecimal sumBetween(LocalDateTime start, LocalDateTime end) {
        BigDecimal email = emailRepository.sumCostBetween(start, end);
        BigDecimal wa = whatsAppRepository.sumCostBetween(start, end);
        return (email != null ? email : BigDecimal.ZERO).add(wa != null ? wa : BigDecimal.ZERO);
    }

    private static boolean isOverLimit(BigDecimal spend, BigDecimal limit) {
        return limit != null && limit.compareTo(BigDecimal.ZERO) > 0
            && spend.compareTo(limit) >= 0;
    }

    private static Integer pct(BigDecimal spend, BigDecimal limit) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) return null;
        return spend.multiply(BigDecimal.valueOf(100))
            .divide(limit, 0, RoundingMode.HALF_UP).intValue();
    }

    @lombok.Data
    public static class CostCheckResult {
        private boolean allowed = true;
        private boolean defer;
        private String reason;
        private BigDecimal dailySpendUsd;
        private BigDecimal monthlySpendUsd;
        private BigDecimal dailyLimitUsd;
        private BigDecimal monthlyLimitUsd;
        private boolean dailyLimitExceeded;
        private boolean monthlyLimitExceeded;
        private String enforceMode;
    }
}
