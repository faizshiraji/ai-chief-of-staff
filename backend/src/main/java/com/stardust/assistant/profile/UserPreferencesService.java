package com.stardust.assistant.profile;

import com.stardust.assistant.cache.AppCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
@Service
@RequiredArgsConstructor
public class UserPreferencesService {

    private static final String CACHE_KEY = "user:prefs:prompt-snippet";

    private final UserPreferencesRepository repository;
    private final AppCacheService cache;

    public UserPreferences get() {
        return repository.findById(1L).orElseGet(this::createDefault);
    }

    @Transactional
    public UserPreferences update(UserPreferencesRequest request) {
        UserPreferences prefs = get();
        if (request.getWorkingHoursStart() != null) prefs.setWorkingHoursStart(request.getWorkingHoursStart());
        if (request.getWorkingHoursEnd() != null) prefs.setWorkingHoursEnd(request.getWorkingHoursEnd());
        if (request.getTimezone() != null) prefs.setTimezone(request.getTimezone());
        if (request.getEscalationRules() != null) prefs.setEscalationRules(request.getEscalationRules());
        if (request.getDepartmentHandlers() != null) prefs.setDepartmentHandlers(request.getDepartmentHandlers());
        if (request.getStandingInstructions() != null) prefs.setStandingInstructions(request.getStandingInstructions());
        if (request.getCommunicationStyle() != null) prefs.setCommunicationStyle(request.getCommunicationStyle());
        if (request.getInternalEmailDomains() != null) prefs.setInternalEmailDomains(request.getInternalEmailDomains());
        UserPreferences saved = repository.save(prefs);
        cache.evict(CACHE_KEY);
        return saved;
    }

    /** Compact block for Claude cached system prompt. */
    public String buildPromptSnippet() {
        return cache.get(CACHE_KEY).orElseGet(() -> {
            UserPreferences p = get();
            String snippet = String.format("""
                User profile (Faiz / Stardust Telecom):
                - Working hours: %s–%s (%s)
                - Communication style: %s
                - Standing instructions: %s
                - Escalation rules: %s
                - Department routing hints: %s
                """,
                p.getWorkingHoursStart(), p.getWorkingHoursEnd(), p.getTimezone(),
                p.getCommunicationStyle(),
                nullToEmpty(p.getStandingInstructions()),
                nullToEmpty(p.getEscalationRules()),
                nullToEmpty(p.getDepartmentHandlers()));
            cache.put(CACHE_KEY, snippet, Duration.ofHours(1));
            return snippet;
        });
    }

    public boolean isInternalEmail(String email) {
        if (email == null || !email.contains("@")) return false;
        String domain = email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
        UserPreferences prefs = get();
        if (prefs.getInternalEmailDomains() == null) return false;
        return Arrays.stream(prefs.getInternalEmailDomains().split(","))
            .map(String::trim)
            .map(String::toLowerCase)
            .anyMatch(d -> !d.isEmpty() && domain.equals(d) || domain.endsWith("." + d));
    }

    private UserPreferences createDefault() {
        UserPreferences p = new UserPreferences();
        p.setId(1L);
        return repository.save(p);
    }

    private static String nullToEmpty(String s) {
        return s != null ? s.trim() : "";
    }
}
