package com.stardust.assistant.contact;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only: same normalized name, one contact email-only and another phone-only.
 * Never merges automatically.
 */
@Service
public class DuplicateContactReportService {

    private final ContactRepository contactRepository;

    public DuplicateContactReportService(ContactRepository contactRepository) {
        this.contactRepository = contactRepository;
    }

    public List<DuplicateContactPairDto> findSuggestedMerges() {
        List<Contact> contacts = contactRepository.findByActiveTrue();
        Map<String, List<Contact>> byName = new LinkedHashMap<>();
        for (Contact c : contacts) {
            String key = normalizeName(c.getName());
            if (key.isBlank()) continue;
            byName.computeIfAbsent(key, k -> new ArrayList<>()).add(c);
        }

        List<DuplicateContactPairDto> pairs = new ArrayList<>();
        for (Map.Entry<String, List<Contact>> e : byName.entrySet()) {
            List<Contact> group = e.getValue();
            if (group.size() < 2) continue;
            List<Contact> emailOnly = group.stream().filter(DuplicateContactReportService::isEmailOnly).toList();
            List<Contact> phoneOnly = group.stream().filter(DuplicateContactReportService::isPhoneOnly).toList();
            for (Contact email : emailOnly) {
                for (Contact phone : phoneOnly) {
                    if (email.getId().equals(phone.getId())) continue;
                    DuplicateContactPairDto dto = new DuplicateContactPairDto();
                    dto.setEmailOnly(email);
                    dto.setPhoneOnly(phone);
                    dto.setNormalizedName(e.getKey());
                    dto.setReason("Same normalized name; one has only email, the other only phone");
                    pairs.add(dto);
                }
            }
        }
        return pairs;
    }

    static String normalizeName(String name) {
        if (name == null) return "";
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    static boolean isEmailOnly(Contact c) {
        boolean hasEmail = c.getEmail() != null && !c.getEmail().isBlank();
        boolean hasPhone = c.getAllPhones() != null && !c.getAllPhones().isEmpty();
        return hasEmail && !hasPhone;
    }

    static boolean isPhoneOnly(Contact c) {
        boolean hasEmail = c.getEmail() != null && !c.getEmail().isBlank();
        boolean hasPhone = c.getAllPhones() != null && !c.getAllPhones().isEmpty();
        return !hasEmail && hasPhone;
    }
}
