package com.stardust.assistant.reliability;

import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.connector.exchange.ExchangeSettings;
import com.stardust.assistant.connector.exchange.ExchangeSettingsService;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExchangeHealthMonitor {

    private final ExchangeSettingsService exchangeSettingsService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AppCacheService cache;

    @Scheduled(fixedDelayString = "${exchange.health.check-ms:120000}")
    public void checkExchangeHealth() {
        var reliability = reliabilitySettingsService.getOrCreate();
        if (!reliability.isExchangeAlertEnabled()) return;

        ExchangeSettings settings = exchangeSettingsService.getActiveSettings();
        if (settings == null || !settings.isEnabled()) return;

        LocalDateTime lastSuccess = settings.getLastSuccessAt();
        if (lastSuccess == null) return;

        long staleMinutes = reliability.getExchangeStaleMinutes();
        Duration since = Duration.between(lastSuccess, LocalDateTime.now());
        if (since.toMinutes() < staleMinutes) return;

        String cacheKey = "exchange:stale:alert:" + LocalDate.now();
        if (cache.get(cacheKey).isPresent()) return;

        String msg = "Exchange polling stale — last success " + lastSuccess
            + (settings.getLastError() != null ? " — " + settings.getLastError() : "");
        log.warn(msg);
        notificationService.sendExchangeAlert("Exchange polling stopped", msg);
        auditService.log("EXCHANGE_STALE", "EXCHANGE", 1L, msg);
        cache.put(cacheKey, "1", Duration.ofHours(1));
    }
}
