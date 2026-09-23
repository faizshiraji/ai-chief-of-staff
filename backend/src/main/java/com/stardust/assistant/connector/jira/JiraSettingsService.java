package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class JiraSettingsService {

    private final JiraSettingsRepository repository;
    private final JiraApiClient apiClient;

    public JiraSettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            JiraSettings s = new JiraSettings();
            s.setId(1L);
            s.setStaleDays(3);
            s.setEnabled(false);
            return repository.save(s);
        });
    }

    public JiraSettings getActiveSettings() {
        JiraSettings s = getOrCreate();
        if (!s.isEnabled()) return null;
        if (s.getSiteUrl() == null || s.getSiteUrl().isBlank()) return null;
        if (s.getAccountEmail() == null || s.getAccountEmail().isBlank()) return null;
        if (s.getApiToken() == null || s.getApiToken().isBlank()) return null;
        return s;
    }

    public boolean isConnected() {
        JiraSettings s = getOrCreate();
        return s.isEnabled()
            && s.getSiteUrl() != null && !s.getSiteUrl().isBlank()
            && s.getAccountEmail() != null && !s.getAccountEmail().isBlank()
            && s.getApiToken() != null && !s.getApiToken().isBlank();
    }

    public JiraSettingsDto getDto() {
        JiraSettings s = getOrCreate();
        JiraSettingsDto dto = new JiraSettingsDto();
        dto.setSiteUrl(s.getSiteUrl());
        dto.setAccountEmail(s.getAccountEmail());
        dto.setProjectKeys(s.getProjectKeys());
        dto.setMyAccountEmail(s.getMyAccountEmail());
        dto.setStaleDays(s.getStaleDays() > 0 ? s.getStaleDays() : 3);
        dto.setEnabled(s.isEnabled());
        dto.setApiTokenSet(s.getApiToken() != null && !s.getApiToken().isBlank());
        dto.setConnected(isConnected());
        dto.setLastSyncAt(s.getLastSyncAt() != null ? s.getLastSyncAt().toString() : null);
        dto.setLastError(s.getLastError());
        return dto;
    }

    @Transactional
    public JiraSettingsDto save(JiraSettingsRequest request) {
        JiraSettings s = getOrCreate();
        if (request.getSiteUrl() != null) s.setSiteUrl(request.getSiteUrl().trim());
        if (request.getAccountEmail() != null) s.setAccountEmail(request.getAccountEmail().trim());
        if (request.getProjectKeys() != null) s.setProjectKeys(request.getProjectKeys().trim());
        if (request.getMyAccountEmail() != null) s.setMyAccountEmail(request.getMyAccountEmail().trim());
        if (request.getStaleDays() != null && request.getStaleDays() > 0) s.setStaleDays(request.getStaleDays());
        if (request.getEnabled() != null) s.setEnabled(request.getEnabled());
        if (request.getApiToken() != null && !request.getApiToken().isBlank()) {
            s.setApiToken(request.getApiToken().trim());
        }
        s.setLastError(null);
        s.setUpdatedAt(LocalDateTime.now());
        repository.save(s);
        return getDto();
    }

    @Transactional
    public void saveEntity(JiraSettings settings) {
        settings.setUpdatedAt(LocalDateTime.now());
        repository.save(settings);
    }

    public Map<String, Object> testConnection(JiraSettingsRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (request != null) {
            save(request);
        }
        JiraSettings settings = getActiveSettings();
        if (settings == null) {
            result.put("success", false);
            result.put("message", "Jira is not fully configured — set site URL, email, API token, and enable sync");
            return result;
        }
        try {
            JiraApiClient.JiraUser user = apiClient.getMyself(settings);
            result.put("success", true);
            result.put("message", "Connected as " + (user.displayName() != null ? user.displayName() : user.email()));
            result.put("accountId", user.accountId());
            result.put("email", user.email());
        } catch (Exception e) {
            log.warn("Jira test failed: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "Connection failed: " + e.getMessage());
        }
        return result;
    }
}
