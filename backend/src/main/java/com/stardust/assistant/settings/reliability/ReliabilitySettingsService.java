package com.stardust.assistant.settings.reliability;

import com.stardust.assistant.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReliabilitySettingsService {

    private final ReliabilitySettingsRepository repository;
    private final AuditService auditService;

    public ReliabilitySettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            ReliabilitySettings s = new ReliabilitySettings();
            s.setId(1L);
            return repository.save(s);
        });
    }

    public ReliabilitySettingsDto getDto() {
        return toDto(getOrCreate());
    }

    @Transactional
    public ReliabilitySettingsDto save(ReliabilitySettingsRequest request) {
        ReliabilitySettings s = getOrCreate();
        if (request.getPauseAi() != null) s.setPauseAi(request.getPauseAi());
        if (request.getQueueOnApiFailure() != null) s.setQueueOnApiFailure(request.getQueueOnApiFailure());
        if (request.getExchangeAlertEnabled() != null) s.setExchangeAlertEnabled(request.getExchangeAlertEnabled());
        if (request.getExchangeStaleMinutes() != null) s.setExchangeStaleMinutes(request.getExchangeStaleMinutes());
        if (request.getWhatsappRetryEnabled() != null) s.setWhatsappRetryEnabled(request.getWhatsappRetryEnabled());
        repository.save(s);
        auditService.log("SETTINGS_CHANGE", "user", "RELIABILITY_SETTINGS", 1L,
            "Reliability settings updated", null);
        return toDto(s);
    }

    public boolean isPauseAi() {
        return getOrCreate().isPauseAi();
    }

    /**
     * Kill switch used when Anthropic billing/credits fail so live + deferred
     * analysis stop issuing HTTP calls until the operator clears Pause AI.
     */
    @Transactional
    public void setPauseAi(boolean pause) {
        ReliabilitySettings s = getOrCreate();
        if (s.isPauseAi() == pause) {
            return;
        }
        s.setPauseAi(pause);
        repository.save(s);
        auditService.log("SETTINGS_CHANGE", "system", "RELIABILITY_SETTINGS", 1L,
            pause ? "AI paused automatically" : "AI pause cleared", null);
    }

    public boolean isQueueOnApiFailure() {
        return getOrCreate().isQueueOnApiFailure();
    }

    private static ReliabilitySettingsDto toDto(ReliabilitySettings s) {
        ReliabilitySettingsDto dto = new ReliabilitySettingsDto();
        dto.setPauseAi(s.isPauseAi());
        dto.setQueueOnApiFailure(s.isQueueOnApiFailure());
        dto.setExchangeAlertEnabled(s.isExchangeAlertEnabled());
        dto.setExchangeStaleMinutes(s.getExchangeStaleMinutes());
        dto.setWhatsappRetryEnabled(s.isWhatsappRetryEnabled());
        return dto;
    }
}
