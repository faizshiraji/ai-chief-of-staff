package com.stardust.assistant.settings.fcm;

import com.stardust.assistant.notification.DeviceTokenRepository;
import com.stardust.assistant.notification.FcmPushService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FcmSettingsService {

    private final FcmSettingsRepository repository;
    private final FcmPushService fcmPushService;
    private final DeviceTokenRepository deviceTokenRepository;

    public FcmSettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            FcmSettings s = new FcmSettings();
            s.setId(1L);
            return repository.save(s);
        });
    }

    public FcmSettingsDto getDto() {
        FcmSettings s = getOrCreate();
        FcmSettingsDto dto = new FcmSettingsDto();
        dto.setEnabled(s.isEnabled());
        dto.setServiceAccountSet(s.getServiceAccountJson() != null && !s.getServiceAccountJson().isBlank());
        dto.setWebApiKey(s.getWebApiKey());
        dto.setProjectId(s.getProjectId());
        dto.setMessagingSenderId(s.getMessagingSenderId());
        dto.setAppId(s.getAppId());
        dto.setVapidPublicKey(s.getVapidPublicKey());
        dto.setConfigured(isWebConfigured(s) && dto.isServiceAccountSet());
        dto.setAvailable(fcmPushService.isAvailable());
        dto.setRegisteredDevices(deviceTokenRepository.findByActiveTrue().size());
        return dto;
    }

    public FcmWebConfigDto getWebConfig() {
        FcmSettings s = getOrCreate();
        FcmWebConfigDto dto = new FcmWebConfigDto();
        boolean ready = s.isEnabled() && isWebConfigured(s);
        dto.setEnabled(ready);
        dto.setApiKey(s.getWebApiKey());
        dto.setProjectId(s.getProjectId());
        dto.setMessagingSenderId(s.getMessagingSenderId());
        dto.setAppId(s.getAppId());
        dto.setVapidKey(s.getVapidPublicKey());
        return dto;
    }

    @Transactional
    public FcmSettingsDto save(FcmSettingsRequest request) {
        FcmSettings s = getOrCreate();
        if (request.getEnabled() != null) s.setEnabled(request.getEnabled());
        if (request.getServiceAccountJson() != null && !request.getServiceAccountJson().isBlank()) {
            s.setServiceAccountJson(request.getServiceAccountJson().trim());
        }
        if (request.getWebApiKey() != null) s.setWebApiKey(blankToNull(request.getWebApiKey()));
        if (request.getProjectId() != null) s.setProjectId(blankToNull(request.getProjectId()));
        if (request.getMessagingSenderId() != null) s.setMessagingSenderId(blankToNull(request.getMessagingSenderId()));
        if (request.getAppId() != null) s.setAppId(blankToNull(request.getAppId()));
        if (request.getVapidPublicKey() != null) s.setVapidPublicKey(blankToNull(request.getVapidPublicKey()));
        repository.save(s);
        fcmPushService.reloadFromSettings(s);
        return getDto();
    }

    public Map<String, Object> test(FcmSettingsRequest request) {
        if (request != null) {
            save(request);
        }
        FcmSettings s = getOrCreate();
        Map<String, Object> result = new LinkedHashMap<>();
        boolean reloaded = fcmPushService.reloadFromSettings(s);
        result.put("success", reloaded);
        result.put("available", fcmPushService.isAvailable());
        if (!reloaded) {
            result.put("message", "FCM not initialized — check service account JSON and enable FCM");
            return result;
        }
        int devices = deviceTokenRepository.findByActiveTrue().size();
        result.put("registeredDevices", devices);
        if (devices > 0) {
            fcmPushService.sendToAllDevices("FCM test", "Push notification configuration is working.");
            result.put("message", "Test push sent to " + devices + " registered device(s)");
        } else {
            result.put("message", "FCM initialized. Open the dashboard in your browser and allow notifications to register a device.");
        }
        return result;
    }

    private boolean isWebConfigured(FcmSettings s) {
        return s.getWebApiKey() != null && !s.getWebApiKey().isBlank()
            && s.getProjectId() != null && !s.getProjectId().isBlank()
            && s.getVapidPublicKey() != null && !s.getVapidPublicKey().isBlank();
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
