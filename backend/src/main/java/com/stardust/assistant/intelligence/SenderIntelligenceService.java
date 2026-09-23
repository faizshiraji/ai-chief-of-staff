package com.stardust.assistant.intelligence;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.profile.UserPreferencesService;
import com.stardust.assistant.util.PhoneNumberUtils;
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
        "manager", "director", "stardust", "mime", "the", "dept", "human", "resource"
    );

    private static final BigDecimal FUZZY_THRESHOLD = BigDecimal.valueOf(0.75);
    private static final BigDecimal SUGGESTION_MIN_CONFIDENCE = BigDecimal.valueOf(0.50);

    private final ContactRepository contactRepository;
    private final UnknownSenderRepository unknownSenderRepository;
    private final UserPreferencesService userPreferencesService;

    public record SenderResolution(Contact contact, int effectivePriority, String matchReason) {}

    public SenderResolution resolve(IncomingMessage message) {
        IncomingMessage lookup = counterpartLookup(message);
        List<Contact> contacts = contactRepository.findByActiveTrue();
        SenderMatchResult match = matchSender(lookup, contacts);

        if (match.getContact() != null && match.isAutoLink()) {
            Contact contact = match.getContact();
            if (match.getMatchReason() != null && match.getMatchReason().startsWith("fuzzy_")) {
                log.info("Fuzzy matched sender {} → {} ({})",
                    identifier(lookup), contact.getName(), match.getMatchReason());
            }
            String reason = MailDirection.isOutbound(message)
                ? "outbound_to_" + match.getMatchReason()
                : match.getMatchReason();
            return new SenderResolution(contact, contact.getPriority(), reason);
        }

        FuzzyMatch fuzzy = null;
        if (match.getContact() != null && match.getConfidence() != null) {
            fuzzy = new FuzzyMatch(match.getContact(), match.getConfidence(), match.getMatchReason());
        }
        String fallbackReason = match.getMatchReason() != null ? match.getMatchReason() : "unknown_sender";
        if (MailDirection.isOutbound(message)) {
            fallbackReason = "outbound_to_" + fallbackReason;
        }
        registerUnknown(lookup, suggestionFrom(fuzzy), fallbackReason);
        return new SenderResolution(null, 3, fallbackReason);
    }

    /**
     * For outbound mail, match contacts against the primary To address
     * so conversation digests key off the counterpart, not the mailbox owner.
     */
    static IncomingMessage counterpartLookup(IncomingMessage message) {
        if (!MailDirection.isOutbound(message)) {
            return message;
        }
        String primaryTo = MailDirection.primaryTo(message.getToEmails());
        if (primaryTo == null || primaryTo.isBlank()) {
            return message;
        }
        IncomingMessage lookup = new IncomingMessage();
        lookup.setSource(message.getSource());
        lookup.setSenderEmail(primaryTo);
        lookup.setSenderName(primaryTo);
        lookup.setSenderPhone(null);
        lookup.setSubject(message.getSubject());
        lookup.setContent(message.getContent());
        lookup.setRawId(message.getRawId());
        lookup.setReceivedAt(message.getReceivedAt());
        lookup.setFolder(message.getFolder());
        lookup.setDirection(message.getDirection());
        lookup.setToEmails(message.getToEmails());
        return lookup;
    }

    public SenderMatchResult matchSender(IncomingMessage message) {
        return matchSender(message, contactRepository.findByActiveTrue());
    }

    public SenderMatchResult matchSender(IncomingMessage message, List<Contact> contacts) {
        Contact exact = findExactMatch(message, contacts);
        if (exact != null) {
            return SenderMatchResult.matched(exact, "exact_match", BigDecimal.ONE, true);
        }

        Contact byIdentifier = findByIdentifierMatch(message, contacts);
        if (byIdentifier != null) {
            return SenderMatchResult.matched(byIdentifier, "identifier_match", BigDecimal.ONE, true);
        }

        Contact byName = findByDisplayNameMatch(message, contacts);
        if (byName != null) {
            return SenderMatchResult.matched(byName, "display_name_match", BigDecimal.valueOf(0.90), true);
        }

        Contact byNormalizedName = findByNormalizedNameMatch(message, contacts);
        if (byNormalizedName != null) {
            return SenderMatchResult.matched(byNormalizedName, "normalized_name_match", BigDecimal.valueOf(0.88), true);
        }

        FuzzyMatch fuzzy = findFuzzyMatch(message, contacts);
        if (fuzzy != null && fuzzy.confidence().compareTo(FUZZY_THRESHOLD) >= 0) {
            return SenderMatchResult.matched(
                fuzzy.contact(), "fuzzy_" + fuzzy.reason(), fuzzy.confidence(), true);
        }

        if (fuzzy != null && fuzzy.confidence().compareTo(SUGGESTION_MIN_CONFIDENCE) >= 0) {
            SenderMatchResult result = SenderMatchResult.none("fuzzy_" + fuzzy.reason());
            result.setContact(fuzzy.contact());
            result.setConfidence(fuzzy.confidence());
            return result;
        }

        if (message.getSenderEmail() != null && userPreferencesService.isInternalEmail(message.getSenderEmail())) {
            return SenderMatchResult.none("internal_domain_p3");
        }
        return SenderMatchResult.none("no_match");
    }

    private Contact findExactMatch(IncomingMessage msg, List<Contact> contacts) {
        return contacts.stream()
            .filter(c -> {
                if (msg.getSenderEmail() != null && c.getEmail() != null
                    && msg.getSenderEmail().equalsIgnoreCase(c.getEmail().trim())) {
                    return true;
                }
                return PhoneNumberUtils.looksLikeRealPhone(msg.getSenderPhone())
                    && c.matchesPhone(msg.getSenderPhone());
            })
            .findFirst()
            .orElse(null);
    }

    private Contact findByIdentifierMatch(IncomingMessage msg, List<Contact> contacts) {
        String emailId = msg.getSenderEmail();
        if (emailId != null && !emailId.isBlank()) {
            String normalized = emailId.trim().toLowerCase(Locale.ROOT);
            for (Contact contact : contacts) {
                if (contact.getEmail() != null
                    && normalized.equals(contact.getEmail().trim().toLowerCase(Locale.ROOT))) {
                    return contact;
                }
            }
        }

        if (PhoneNumberUtils.looksLikeRealPhone(msg.getSenderPhone())) {
            String phone = PhoneNumberUtils.digitsOnly(msg.getSenderPhone());
            for (Contact contact : contacts) {
                if (contact.matchesPhone(phone)) {
                    return contact;
                }
            }
        }
        return null;
    }

    private Contact findByNormalizedNameMatch(IncomingMessage msg, List<Contact> contacts) {
        String senderNorm = normalizePersonName(msg.getSenderName());
        if (senderNorm.isBlank()) {
            return null;
        }
        for (Contact contact : contacts) {
            String contactNorm = normalizePersonName(contact.getName());
            if (!contactNorm.isBlank() && senderNorm.equals(contactNorm)) {
                return contact;
            }
        }
        return null;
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

        if (best == null && msg.getSenderEmail() != null) {
            best = matchContactByEmailLocalPart(msg.getSenderEmail(), msg.getSenderName(), contacts);
        }
        return best;
    }

    private Contact matchContactByEmailLocalPart(String email, String displayName, List<Contact> contacts) {
        String localPart = emailLocalPart(email);
        if (localPart == null) {
            return null;
        }
        for (Contact contact : contacts) {
            if (contact.getEmail() == null) continue;
            String contactLocal = emailLocalPart(contact.getEmail());
            if (localPart.equals(contactLocal)) {
                return contact;
            }
        }

        Set<String> senderTokens = significantNameTokens(displayName);
        if (senderTokens.isEmpty()) {
            return null;
        }
        String[] localTokens = localPart.replace('.', ' ').replace('_', ' ').split("\\s+");
        Set<String> localSet = Arrays.stream(localTokens)
            .filter(t -> t.length() >= 3)
            .collect(Collectors.toSet());
        if (localSet.isEmpty()) {
            return null;
        }

        Contact best = null;
        int bestOverlap = 0;
        for (Contact contact : contacts) {
            Set<String> contactTokens = significantNameTokens(contact.getName());
            if (contactTokens.isEmpty()) continue;
            long overlap = contactTokens.stream().filter(localSet::contains).count();
            if (overlap >= 2 && overlap > bestOverlap) {
                bestOverlap = (int) overlap;
                best = contact;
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
                if (msg.getSenderEmail().equalsIgnoreCase(c.getEmail().trim())) {
                    score = score.add(BigDecimal.ONE);
                    reason.append("email_exact;");
                    anchored = true;
                } else {
                    String emailDomain = domain(msg.getSenderEmail());
                    String contactDomain = domain(c.getEmail());
                    if (emailDomain != null && emailDomain.equalsIgnoreCase(contactDomain)) {
                        Set<String> senderTokens = significantNameTokens(msg.getSenderName());
                        Set<String> contactTokens = significantNameTokens(c.getName());
                        long nameOverlap = senderTokens.isEmpty() || contactTokens.isEmpty()
                            ? 0
                            : senderTokens.stream().filter(contactTokens::contains).count();
                        if (nameOverlap >= 1) {
                            score = score.add(BigDecimal.valueOf(0.35));
                            reason.append("domain_name;");
                            anchored = true;
                        }
                    }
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

            if (PhoneNumberUtils.looksLikeRealPhone(msg.getSenderPhone())
                && c.matchesPhoneSuffix(msg.getSenderPhone())) {
                score = score.add(BigDecimal.valueOf(0.50));
                reason.append("phone_suffix;");
                anchored = true;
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
        if (fuzzy != null && fuzzy.confidence().compareTo(SUGGESTION_MIN_CONFIDENCE) >= 0) {
            record.setSuggestedContactId(fuzzy.contact().getId());
            record.setMatchConfidence(fuzzy.confidence());
            record.setMatchReason(fuzzy.reason());
        } else {
            record.setSuggestedContactId(null);
            record.setMatchConfidence(null);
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
            } else if (PhoneNumberUtils.looksLikeRealPhone(unknown.getIdentifier())) {
                contact.setPhone(PhoneNumberUtils.digitsOnly(unknown.getIdentifier()));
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
            } else if ("WHATSAPP".equals(unknown.getSource())
                && PhoneNumberUtils.looksLikeRealPhone(unknown.getIdentifier())) {
                contact.addPhoneIfMissing(unknown.getIdentifier());
                contactRepository.save(contact);
            } else if ("WHATSAPP".equals(unknown.getSource())
                && unknown.getDisplayName() != null && !unknown.getDisplayName().isBlank()
                && (contact.getName() == null || contact.getName().isBlank())) {
                contact.setName(unknown.getDisplayName().trim());
                contactRepository.save(contact);
            }
        }

        unknown.setStatus("CLASSIFIED");
        unknown.setSuggestedContactId(contactId);
        unknown.setClassifiedAt(java.time.LocalDateTime.now());
        return unknownSenderRepository.save(unknown);
    }

    private static FuzzyMatch suggestionFrom(FuzzyMatch fuzzy) {
        if (fuzzy != null && fuzzy.confidence().compareTo(SUGGESTION_MIN_CONFIDENCE) >= 0) {
            return fuzzy;
        }
        return null;
    }

    private static String identifier(IncomingMessage msg) {
        if (msg.getSenderEmail() != null && !msg.getSenderEmail().isBlank()) return msg.getSenderEmail().trim();
        if (PhoneNumberUtils.looksLikeRealPhone(msg.getSenderPhone())) {
            return PhoneNumberUtils.digitsOnly(msg.getSenderPhone());
        }
        return null;
    }

    private static String domain(String email) {
        if (email == null || !email.contains("@")) return null;
        return email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
    }

    private static String emailLocalPart(String email) {
        if (email == null || !email.contains("@")) return null;
        return email.substring(0, email.indexOf('@')).trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizePersonName(String name) {
        if (name == null) return "";
        return name.trim().toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9\\s]", " ")
            .replaceAll("\\s+", " ")
            .trim();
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
