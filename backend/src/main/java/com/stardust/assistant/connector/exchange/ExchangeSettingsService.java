package com.stardust.assistant.connector.exchange;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExchangeSettingsService {

    private final ExchangeSettingsRepository repository;
    private final ExchangeMailService mailService;
    private final ExchangeEwsService ewsService;
    private final ExchangeImapService imapService;

    public ExchangeSettings getOrCreate() {
        return repository.findById(1L).orElseGet(() -> {
            ExchangeSettings s = new ExchangeSettings();
            s.setId(1L);
            s.setEmail("faiz.shiraji@cg-bd.com");
            s.setUsername("faiz.shiraji@cg-bd.com");
            s.setConnectionType("EWS");
            s.setExchangeServer("");
            s.setImapPort(993);
            s.setUseSsl(true);
            s.setEnabled(false);
            return repository.save(s);
        });
    }

    public ExchangeSettingsDto getDto() {
        ExchangeSettings s = getOrCreate();
        ExchangeSettingsDto dto = new ExchangeSettingsDto();
        dto.setEmail(s.getEmail());
        dto.setUsername(s.getUsername());
        dto.setConnectionType(s.getConnectionType());
        dto.setExchangeServer(s.getExchangeServer());
        dto.setImapHost(s.getImapHost());
        dto.setImapPort(s.getImapPort());
        dto.setUseSsl(s.isUseSsl());
        dto.setDomain(s.getDomain());
        dto.setEnabled(s.isEnabled());
        dto.setPasswordSet(s.getPassword() != null && !s.getPassword().isBlank());
        dto.setConnected(isConnected(s));
        dto.setLastError(s.getLastError());
        dto.setCalendarLastSyncAt(s.getCalendarLastSyncAt() != null
            ? s.getCalendarLastSyncAt().toString() : null);
        dto.setCalendarLastError(s.getCalendarLastError());
        return dto;
    }

    @Transactional
    public ExchangeSettingsDto save(ExchangeSettingsRequest request) {
        ExchangeSettings s = getOrCreate();
        s.setEmail(request.getEmail());
        s.setUsername(request.getUsername());
        s.setConnectionType(request.getConnectionType());
        s.setExchangeServer(request.getExchangeServer());
        s.setImapHost(request.getImapHost());
        s.setImapPort(request.getImapPort());
        s.setUseSsl(request.isUseSsl());
        s.setDomain(request.getDomain());
        s.setEnabled(request.isEnabled());

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            s.setPassword(request.getPassword());
        }

        s.setLastError(null);
        repository.save(s);
        return getDto();
    }

    public ExchangeSettings getActiveSettings() {
        ExchangeSettings s = getOrCreate();
        if (!s.isEnabled()) return null;
        if (s.getPassword() == null || s.getPassword().isBlank()) return null;
        if (s.getEmail() == null || s.getEmail().isBlank()) return null;

        boolean ews = s.getConnectionType() == null || "EWS".equalsIgnoreCase(s.getConnectionType());
        if (!ews) {
            if (s.getImapHost() == null || s.getImapHost().isBlank()) {
                if (s.getExchangeServer() == null || s.getExchangeServer().isBlank()) return null;
            }
        }

        return s;
    }

    public boolean isConnected() {
        return isConnected(getOrCreate());
    }

    public String getAccountEmail() {
        ExchangeSettings s = getOrCreate();
        return s.getEmail();
    }

    @Transactional
    public void markSuccess() {
        ExchangeSettings s = getOrCreate();
        s.setLastSuccessAt(LocalDateTime.now());
        s.setLastError(null);
        repository.save(s);
    }

    @Transactional
    public void markError(String error) {
        ExchangeSettings s = getOrCreate();
        s.setLastError(error);
        repository.save(s);
    }

    public String testConnection(ExchangeSettingsRequest request) {
        Map<String, Object> result = testConnectionDetailed(request);
        return (String) result.get("message");
    }

    public Map<String, Object> testConnectionDetailed(ExchangeSettingsRequest request) {
        ExchangeSettings test = buildTestSettings(request);
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("success", false);
        result.put("server", test.getExchangeServer() != null && !test.getExchangeServer().isBlank()
            ? test.getExchangeServer() : test.getImapHost());
        result.put("email", test.getEmail());

        boolean ews = test.getConnectionType() == null || "EWS".equalsIgnoreCase(test.getConnectionType());

        if (ews) {
            try {
                ewsService.testConnection(test);
                markSuccess();
                result.put("success", true);
                result.put("method", "EWS");
                result.put("message", "Connection successful via EWS");
                return result;
            } catch (Exception e) {
                result.put("ewsError", ExchangeAuthHelper.formatError(e));
            }
            try {
                imapService.testConnection(test);
                markSuccess();
                result.put("success", true);
                result.put("method", "IMAP (fallback)");
                result.put("message", "EWS failed but IMAP connected successfully");
                return result;
            } catch (Exception e) {
                result.put("imapError", ExchangeAuthHelper.formatError(e));
                result.put("message", "EWS: " + result.get("ewsError") + " | IMAP: " + result.get("imapError"));
                return result;
            }
        }

        try {
            imapService.testConnection(test);
            markSuccess();
            result.put("success", true);
            result.put("method", "IMAP");
            result.put("message", "Connection successful via IMAP");
        } catch (Exception e) {
            result.put("imapError", ExchangeAuthHelper.formatError(e));
            result.put("message", ExchangeAuthHelper.formatError(e));
        }
        return result;
    }

    private ExchangeSettings buildTestSettings(ExchangeSettingsRequest request) {
        ExchangeSettings existing = getOrCreate();
        ExchangeSettings test = new ExchangeSettings();
        test.setEmail(request.getEmail());
        test.setUsername(request.getUsername());
        test.setConnectionType(request.getConnectionType());
        test.setExchangeServer(request.getExchangeServer());
        test.setImapHost(request.getImapHost());
        test.setImapPort(request.getImapPort());
        test.setUseSsl(request.isUseSsl());
        test.setDomain(request.getDomain());

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            test.setPassword(request.getPassword());
        } else {
            test.setPassword(existing.getPassword());
        }
        return test;
    }

    private boolean isConnected(ExchangeSettings s) {
        if (!s.isEnabled()) return false;
        if (s.getPassword() == null || s.getPassword().isBlank()) return false;
        if (s.getEmail() == null || s.getEmail().isBlank()) return false;

        boolean ews = s.getConnectionType() == null || "EWS".equalsIgnoreCase(s.getConnectionType());
        if (ews) return true;

        return s.getImapHost() != null && !s.getImapHost().isBlank();
    }
}
