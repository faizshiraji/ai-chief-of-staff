package com.stardust.assistant.settings.cost;

import com.stardust.assistant.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CostSettingsService {

    private final CostSettingsRepository repository;
    private final AuditService auditService;

    public CostSettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            CostSettings s = new CostSettings();
            s.setId(1L);
            return repository.save(s);
        });
    }

    public CostSettingsDto getDto() {
        return toDto(getOrCreate());
    }

    @Transactional
    public CostSettingsDto save(CostSettingsRequest request) {
        CostSettings s = getOrCreate();
        if (request.getDailyLimitUsd() != null) s.setDailyLimitUsd(request.getDailyLimitUsd());
        if (request.getMonthlyLimitUsd() != null) s.setMonthlyLimitUsd(request.getMonthlyLimitUsd());
        if (request.getAlertEnabled() != null) s.setAlertEnabled(request.getAlertEnabled());
        if (request.getAlertThresholdPct() != null) s.setAlertThresholdPct(request.getAlertThresholdPct());
        if (request.getEnforceMode() != null && !request.getEnforceMode().isBlank()) {
            s.setEnforceMode(request.getEnforceMode().trim().toUpperCase());
        }
        if (request.getRealtimeStarredOverride() != null) {
            s.setRealtimeStarredOverride(request.getRealtimeStarredOverride());
        }
        if (request.getSmartExtractEnabled() != null) {
            s.setSmartExtractEnabled(request.getSmartExtractEnabled());
        }
        repository.save(s);
        auditService.log("SETTINGS_CHANGE", "user", "COST_SETTINGS", 1L,
            "Cost limits updated", null);
        return toDto(s);
    }

    public boolean isSmartExtractEnabled() {
        return getOrCreate().isSmartExtractEnabled();
    }

    public boolean isRealtimeStarredOverrideEnabled() {
        return getOrCreate().isRealtimeStarredOverride();
    }

    private static CostSettingsDto toDto(CostSettings s) {
        CostSettingsDto dto = new CostSettingsDto();
        dto.setDailyLimitUsd(s.getDailyLimitUsd());
        dto.setMonthlyLimitUsd(s.getMonthlyLimitUsd());
        dto.setAlertEnabled(s.isAlertEnabled());
        dto.setAlertThresholdPct(s.getAlertThresholdPct());
        dto.setEnforceMode(s.getEnforceMode());
        dto.setRealtimeStarredOverride(s.isRealtimeStarredOverride());
        dto.setSmartExtractEnabled(s.isSmartExtractEnabled());
        return dto;
    }
}
