package com.stardust.assistant.message;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.cache.ContactListCacheService;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.intelligence.UnknownSender;
import com.stardust.assistant.intelligence.UnknownSenderRepository;
import com.stardust.assistant.util.PhoneNumberUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class WhatsAppPhoneRepairService {

    private final ContactRepository contactRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final UnknownSenderRepository unknownSenderRepository;
    private final ContactListCacheService contactListCacheService;

    @Transactional
    public Map<String, Object> repairAll() {
        int contactsFixed = repairContacts();
        int messagesFixed = repairMessages();
        int unknownFixed = repairUnknownSenders();
        contactListCacheService.invalidate();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contactsFixed", contactsFixed);
        result.put("messagesFixed", messagesFixed);
        result.put("unknownSendersFixed", unknownFixed);
        return result;
    }

    private int repairContacts() {
        int fixed = 0;
        for (Contact contact : contactRepository.findAll()) {
            if (!hasLidPhone(contact)) {
                continue;
            }
            String realPhone = resolveRealPhone(contact.getId(), contact.getName());
            List<String> cleaned = stripLidPhones(contact.getAllPhones());
            if (realPhone != null && !cleaned.contains(realPhone)) {
                cleaned.add(0, realPhone);
            }
            if (cleaned.isEmpty() && contact.getEmail() != null && !contact.getEmail().isBlank()) {
                contact.setPhoneNumbers(cleaned);
                contactRepository.save(contact);
                fixed++;
                log.info("Cleared WhatsApp LID from contact #{} ({})", contact.getId(), contact.getName());
                continue;
            }
            if (!phonesEqual(contact.getAllPhones(), cleaned)) {
                contact.setPhoneNumbers(cleaned);
                contactRepository.save(contact);
                fixed++;
                log.info("Repaired contact #{} ({}) phones → {}", contact.getId(), contact.getName(), cleaned);
            }
        }
        return fixed;
    }

    private int repairMessages() {
        int fixed = 0;
        for (WhatsAppMessageRecord record : whatsAppRepository.findAll()) {
            if (!PhoneNumberUtils.looksLikeWhatsAppLid(record.getSenderPhone())) {
                continue;
            }
            String realPhone = resolveRealPhone(record.getContactId(), record.getSenderName());
            if (realPhone == null) {
                continue;
            }
            record.setSenderPhone(realPhone);
            whatsAppRepository.save(record);
            fixed++;
            log.info("Repaired WhatsApp message #{} sender phone → {}", record.getId(), realPhone);
        }
        return fixed;
    }

    private int repairUnknownSenders() {
        int fixed = 0;
        for (UnknownSender unknown : unknownSenderRepository.findAll()) {
            if (!"WHATSAPP".equalsIgnoreCase(unknown.getSource())) {
                continue;
            }
            if (!PhoneNumberUtils.looksLikeWhatsAppLid(unknown.getIdentifier())) {
                continue;
            }
            String realPhone = resolveRealPhone(unknown.getSuggestedContactId(), unknown.getDisplayName());
            if (realPhone == null) {
                continue;
            }
            unknown.setIdentifier(realPhone);
            unknownSenderRepository.save(unknown);
            fixed++;
        }
        return fixed;
    }

    private String resolveRealPhone(Long contactId, String displayName) {
        if (contactId != null) {
            for (String phone : whatsAppRepository.findDistinctSenderPhonesByContactId(contactId)) {
                if (PhoneNumberUtils.looksLikeRealPhone(phone)) {
                    return PhoneNumberUtils.digitsOnly(phone);
                }
            }
        }
        if (displayName != null && !displayName.isBlank()) {
            for (String phone : whatsAppRepository.findDistinctSenderPhonesBySenderName(displayName.trim())) {
                if (PhoneNumberUtils.looksLikeRealPhone(phone)) {
                    return PhoneNumberUtils.digitsOnly(phone);
                }
            }
            String normalized = normalizeName(displayName);
            if (!normalized.isBlank()) {
                for (String phone : whatsAppRepository.findDistinctSenderPhonesBySenderNameLike(normalized)) {
                    if (PhoneNumberUtils.looksLikeRealPhone(phone)) {
                        return PhoneNumberUtils.digitsOnly(phone);
                    }
                }
            }
        }
        return null;
    }

    private static boolean hasLidPhone(Contact contact) {
        return contact.getAllPhones().stream().anyMatch(PhoneNumberUtils::looksLikeWhatsAppLid);
    }

    private static List<String> stripLidPhones(List<String> phones) {
        Set<String> cleaned = new LinkedHashSet<>();
        for (String phone : phones) {
            if (phone == null || phone.isBlank()) {
                continue;
            }
            if (PhoneNumberUtils.looksLikeWhatsAppLid(phone)) {
                continue;
            }
            if (PhoneNumberUtils.looksLikeRealPhone(phone)) {
                cleaned.add(PhoneNumberUtils.digitsOnly(phone));
            } else {
                cleaned.add(phone.trim());
            }
        }
        return new ArrayList<>(cleaned);
    }

    private static boolean phonesEqual(List<String> left, List<String> right) {
        if (left.size() != right.size()) {
            return false;
        }
        for (int i = 0; i < left.size(); i++) {
            if (!left.get(i).equals(right.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
