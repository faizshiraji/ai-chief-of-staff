package com.stardust.assistant.intelligence;

import com.stardust.assistant.cache.ContactListCacheService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class UnknownSenderSyncService {

    private static final BigDecimal SUGGESTION_MIN_CONFIDENCE = BigDecimal.valueOf(0.50);

    private final UnknownSenderRepository unknownSenderRepository;
    private final ContactRepository contactRepository;
    private final SenderIntelligenceService senderIntelligenceService;
    private final ContactListCacheService contactListCacheService;

    @Transactional
    public Map<String, Object> syncPending() {
        List<Contact> contacts = contactRepository.findByActiveTrue();
        int autoLinked = 0;
        int suggestionsUpdated = 0;
        int unchanged = 0;

        for (UnknownSender unknown : unknownSenderRepository.findByStatusOrderByCreatedAtDesc("PENDING")) {
            SenderMatchResult match = senderIntelligenceService.matchSender(toMessage(unknown), contacts);
            if (match.getContact() != null && match.isAutoLink()) {
                senderIntelligenceService.classify(unknown.getId(), match.getContact().getId(), false);
                autoLinked++;
                log.info("Auto-linked unknown #{} ({}) → contact #{} ({})",
                    unknown.getId(), unknown.getIdentifier(), match.getContact().getId(), match.getContact().getName());
                continue;
            }

            boolean changed = updateSuggestion(unknown, match);
            if (changed) {
                unknownSenderRepository.save(unknown);
                suggestionsUpdated++;
            } else {
                unchanged++;
            }
        }

        if (autoLinked > 0) {
            contactListCacheService.invalidate();
        }

        long remaining = unknownSenderRepository.findByStatusOrderByCreatedAtDesc("PENDING").size();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("autoLinked", autoLinked);
        result.put("suggestionsUpdated", suggestionsUpdated);
        result.put("unchanged", unchanged);
        result.put("remaining", remaining);
        return result;
    }

    private boolean updateSuggestion(UnknownSender unknown, SenderMatchResult match) {
        Long newSuggestion = null;
        BigDecimal newConfidence = null;
        String newReason = match.getMatchReason();

        if (match.getContact() != null
            && match.getConfidence() != null
            && match.getConfidence().compareTo(SUGGESTION_MIN_CONFIDENCE) >= 0) {
            newSuggestion = match.getContact().getId();
            newConfidence = match.getConfidence();
        }

        boolean changed = !equals(unknown.getSuggestedContactId(), newSuggestion)
            || !equals(unknown.getMatchConfidence(), newConfidence)
            || !equals(unknown.getMatchReason(), newReason);

        unknown.setSuggestedContactId(newSuggestion);
        unknown.setMatchConfidence(newConfidence);
        unknown.setMatchReason(newReason);
        return changed;
    }

    private static IncomingMessage toMessage(UnknownSender unknown) {
        IncomingMessage message = new IncomingMessage();
        if ("WHATSAPP".equalsIgnoreCase(unknown.getSource())) {
            message.setSource("whatsapp");
            message.setSenderPhone(unknown.getIdentifier());
        } else {
            message.setSource("exchange");
            message.setSenderEmail(unknown.getIdentifier());
        }
        message.setSenderName(unknown.getDisplayName());
        message.setSubject(unknown.getSampleSubject());
        message.setContent(unknown.getSampleBody());
        return message;
    }

    private static boolean equals(Object left, Object right) {
        if (left == null && right == null) return true;
        if (left == null || right == null) return false;
        return left.equals(right);
    }
}
