package com.stardust.assistant.memory;

import com.stardust.assistant.ai.AnalysisContextService;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.profile.UserPreferencesService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Builds the dynamic Claude context block using DB-backed memory + cached snippets.
 * Relationship briefs come from contact_memories; live notes/calendar/tasks are slimmed.
 */
@Service
@RequiredArgsConstructor
public class MemoryContextService {

    private final ContactMemoryService contactMemoryService;
    private final AnalysisContextService analysisContextService;
    private final UserPreferencesService userPreferencesService;
    private final AppCacheService cache;

    public String buildDynamicContext(Contact sender, Long messageRecordId, String messageSource) {
        return buildDynamicContext(sender, recordIdSenderName(sender), messageRecordId, messageSource);
    }

    public String buildDynamicContext(Contact sender, String senderDisplayName,
                                      Long messageRecordId, String messageSource) {
        Long contactId = sender != null ? sender.getId() : null;
        String nameKey = senderDisplayName != null ? senderDisplayName.trim().toLowerCase() : "none";
        String cacheKey = "context:dynamic:" + (contactId != null ? contactId : nameKey)
            + ":" + (messageRecordId != null ? messageRecordId : "0");

        return cache.get(cacheKey).orElseGet(() -> {
            StringBuilder sb = new StringBuilder();

            String memoryBrief = contactMemoryService.buildBriefForPrompt(contactId);
            if (!memoryBrief.isBlank()) {
                sb.append(memoryBrief).append("\n\n");
            }

            String liveContext = analysisContextService.buildContext(
                sender, senderDisplayName, messageRecordId, messageSource);
            if (!liveContext.isBlank()) {
                sb.append(liveContext.trim()).append("\n");
            }

            String result = sb.toString().trim();
            if (!result.isBlank()) {
                cache.put(cacheKey, result, Duration.ofMinutes(5));
            }
            return result;
        });
    }

    private static String recordIdSenderName(Contact sender) {
        return sender != null ? sender.getName() : null;
    }

    public String buildCachedUserProfileBlock() {
        return userPreferencesService.buildPromptSnippet();
    }
}
