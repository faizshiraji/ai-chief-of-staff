package com.stardust.assistant.intelligence;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.profile.UserPreferencesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SenderIntelligenceService {

    private static final Set<String> GENERIC_NAME_TOKENS = Set.of(
        "md", "mr", "mrs", "ms", "dr", "prof", "ceo", "coo", "cfo", "cto", "gm", "agm", "dgm",
        "manager", "director", "stardust", "mime", "the"
    );

    private static final BigDecimal FUZZY_THRESHOLD = BigDecimal.valueOf(0.75);

    private final ContactRepository contactRepository;
    private final UnknownSenderRepository unknownSenderRepository;
    private final UserPreferencesService userPreferencesService;

    public record SenderResolution(Contact contact, int effectivePriority, String matchReason) {}

    public SenderResolution resolve(IncomingMessage message) {
        List<Contact> contacts = contactRepository.findByActiveTrue();

        Contact exact = findExactMatch(message, contacts);
        if (exact != null) {
            return new SenderResolution(exact, exact.getPriority(), "exact_match");
        }

        Contact byName = findByDisplayNameMatch(message, contacts);
        if (byName != null) {
            return new SenderResolution(byName, byName.getPriority(), "display_name_match");
        }

        FuzzyMatch fuzzy = findFuzzyMatch(message, contacts);
        if (fuzzy != null && fuzzy.confidence().compareTo(FUZZY_THRESHOLD) >= 0) {
            log.info("Fuzzy matched sender {} → {} ({})", identifier(message), fuzzy.contact().getName(), fuzzy.reason());
            return new SenderResolution(fuzzy.contact(), fuzzy.contact().getPriority(), fuzzy.reason());
        }

        if (message.getSenderEmail() != null && userPreferencesService.isInternalEmail(message.getSenderEmail())) {
            registerUnknown(message, fuzzy, "internal_domain_p3");
            return new SenderResolution(null, 3, "internal_unknown_p3");
        }

        registerUnknown(message, fuzzy, "no_match");
        return new SenderResolution(null, 3, "unknown_sender");
    }

    private Contact findExactMatch(IncomingMessage msg, List<Contact> contacts) {
        String msgPhone = normalizePhone(msg.getSenderPhone());
        return contacts.stream()
            .filter(c -> {
                if (msg.getSenderEmail() != null && msg.getSenderEmail().equalsIgnoreCase(c.getEmail())) {
                    return true;
                }
                if (msgPhone != null && msgPhone.length() >= 10 && c.getPhone() != null) {
                    String contactPhone = normalizePhone(c.getPhone());
                    return contactPhone != null && contactPhone.length() >= 10 && contactPhone.equals(msgPhone);
                }
                return false;
            })
            .findFirst()
            .orElse(null);
    }

    private Contact findByDisplayNameMatch(IncomingMessage msg, List<Contact> contacts) {
        if (msg.getSenderName() == null || msg.getSenderName().isBlank()) return null;

        Set<String> senderTokens = significantNameTokens(msg.getSenderName());
        if (senderTokens.isEmpty()) return null;

        Contact best = null;
        int bestOverlap = 0;

        for (Contact c : contacts) {
            if (c.getName() == null || c.getName().isBlank()) continue;
            Set<String> contactTokens = significantNameTokens(c.getName());
            if (contactTokens.isEmpty()) continue;

            long overlap = senderTokens.stream().filter(contactTokens::contains).count();
            if (overlap >= 2 && overlap > bestOverlap) {
                bestOverlap = (int) overlap;
                best = c;
            } else if (overlap == 1 && senderTokens.size() == 1 && contactTokens.size() == 1 && best == null) {
                best = c;
                bestOverlap = 1;
            }
        }
        return best;
    }

    private FuzzyMatch findFuzzyMatch(IncomingMessage msg, List<Contact> contacts) {
        FuzzyMatch best = null;
        for (Contact c : contacts) {
            BigDecimal score = BigDecimal.ZERO;
            StringBuilder reason = new StringBuilder();
            boolean anchored = false;

            if (msg.getSenderEmail() != null && c.getEmail() != null) {
                String emailDomain = domain(msg.getSenderEmail());
                String contactDomain = domain(c.getEmail());
                if (emailDomain != null && emailDomain.equalsIgnoreCase(contactDomain)) {
                    score = score.add(BigDecimal.valueOf(0.35));
                    reason.append("domain;");
                    anchored = true;
                }
            }

            if (msg.getSenderName() != null && c.getName() != null) {
                Set<String> senderTokens = significantNameTokens(msg.getSenderName());
                Set<String> contactTokens = significantNameTokens(c.getName());
                if (!senderTokens.isEmpty() && !contactTokens.isEmpty()) {
                    long overlap = senderTokens.stream().filter(contactTokens::contains).count();
                    if (overlap >= 2) {
                        score = score.add(BigDecimal.valueOf(0.55));
                        reason.append("name_tokens;");
                        anchored = true;
                    } else if (overlap == 1 && senderTokens.size() == 1) {
                        score = score.add(BigDecimal.valueOf(0.40));
                        reason.append("name_token;");
                        anchored = true;
                    }
                }
            }

            String msgPhone = normalizePhone(msg.getSenderPhone());
            if (msgPhone != null && msgPhone.length() >= 10 && c.getPhone() != null) {
                String contactPhone = normalizePhone(c.getPhone());
                if (contactPhone != null && contactPhone.length() >= 10
                        && contactPhone.endsWith(msgPhone.substring(Math.max(0, msgPhone.length() - 10)))) {
                    score = score.add(BigDecimal.valueOf(0.50));
                    reason.append("phone_suffix;");
                    anchored = true;
                }
            }

            if (!anchored) {
                continue;
            }

            if (score.compareTo(BigDecimal.ZERO) > 0) {
                score = score.min(BigDecimal.ONE).setScale(2, RoundingMode.HALF_UP);
                FuzzyMatch candidate = new FuzzyMatch(c, score, reason.toString());
                if (best == null || candidate.confidence().compareTo(best.confidence()) > 0) {
                    best = candidate;
                }
            }
        }
        return best;
    }

    @Transactional
    public void registerUnknown(IncomingMessage message, FuzzyMatch fuzzy, String fallbackReason) {
        String source = "whatsapp".equalsIgnoreCase(message.getSource()) ? "WHATSAPP" : "EMAIL";
        String id = identifier(message);
        if (id == null || id.isBlank()) return;

        UnknownSender record = unknownSenderRepository.findBySourceAndIdentifier(source, id)
            .orElseGet(UnknownSender::new);

        if (record.getId() == null) {
            record.setSource(source);
            record.setIdentifier(id);
            record.setStatus("PENDING");
        } else if ("CLASSIFIED".equals(record.getStatus())) {
            return;
        }

        record.setDisplayName(message.getSenderName());
        record.setSampleSubject(message.getSubject());
        record.setSampleBody(truncate(message.getContent(), 500));
        if (fuzzy != null) {
            record.setSuggestedContactId(fuzzy.contact().getId());
            record.setMatchConfidence(fuzzy.confidence());
            record.setMatchReason(fuzzy.reason());
        } else {
            record.setMatchReason(fallbackReason);
        }
        unknownSenderRepository.save(record);
    }

    @Transactional
    public UnknownSender classify(Long unknownSenderId, Long contactId, boolean createContact) {
        UnknownSender unknown = unknownSenderRepository.findById(unknownSenderId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown sender not found"));

        if (createContact && contactId == null) {
            Contact contact = new Contact();
            contact.setName(unknown.getDisplayName() != null ? unknown.getDisplayName() : unknown.getIdentifier());
            if ("EMAIL".equals(unknown.getSource())) {
                contact.setEmail(unknown.getIdentifier());
            } else {
                contact.setPhone(unknown.getIdentifier());
            }
            contact.setPriority(3);
            contact.setRelationship("colleague");
            contact.setActive(true);
            contact = contactRepository.save(contact);
            contactId = contact.getId();
        }

        if (contactId != null) {
            Contact contact = contactRepository.findById(contactId).orElseThrow();
            if ("EMAIL".equals(unknown.getSource()) && (contact.getEmail() == null || contact.getEmail().isBlank())) {
                contact.setEmail(unknown.getIdentifier());
                contactRepository.save(contact);
            } else if ("WHATSAPP".equals(unknown.getSource()) && (contact.getPhone() == null || contact.getPhone().isBlank())) {
                contact.setPhone(unknown.getIdentifier());
                contactRepository.save(contact);
            }
        }

        unknown.setStatus("CLASSIFIED");
        unknown.setSuggestedContactId(contactId);
        unknown.setClassifiedAt(java.time.LocalDateTime.now());
        return unknownSenderRepository.save(unknown);
    }

    private static String identifier(IncomingMessage msg) {
        if (msg.getSenderEmail() != null && !msg.getSenderEmail().isBlank()) return msg.getSenderEmail().trim();
        if (msg.getSenderPhone() != null && !msg.getSenderPhone().isBlank()) return msg.getSenderPhone().trim();
        return null;
    }

    private static String domain(String email) {
        if (email == null || !email.contains("@")) return null;
        return email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
    }

    private static String normalizePhone(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("\\D", "");
        if (digits.startsWith("880") && digits.length() > 10) {
            return digits;
        }
        return digits.replaceFirst("^\\+", "");
    }

    private static Set<String> significantNameTokens(String name) {
        return Arrays.stream(name.toLowerCase(Locale.ROOT).split("\\s+"))
            .map(s -> s.replaceAll("[^a-z0-9]", ""))
            .filter(t -> t.length() >= 3)
            .filter(t -> !GENERIC_NAME_TOKENS.contains(t))
            .collect(Collectors.toCollection(HashSet::new));
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private record FuzzyMatch(Contact contact, BigDecimal confidence, String reason) {}
}
