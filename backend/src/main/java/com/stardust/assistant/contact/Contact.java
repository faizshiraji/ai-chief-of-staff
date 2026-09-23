package com.stardust.assistant.contact;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.stardust.assistant.util.PhoneNumberUtils;
import jakarta.persistence.*;
import lombok.Data;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "contacts")
@Data
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String phone;      // Primary WhatsApp number with country code
    private String phones;     // Additional mobiles, comma-separated

    // 1 = CEO/Senior Boss, 2 = Manager, 3 = Peer/Colleague, 4 = Junior
    private int priority;

    private String role;       // "Finance Analyst", "Project Manager" etc.
    private String relationship; // "boss", "team", "client", "vendor"

    private String jiraAccountId;

    // Skill tags for smart delegation (comma-separated)
    private String tags;       // "pricing,finance,amc"

    @Column(columnDefinition = "TEXT")
    private String analysisNotes; // Person-specific context for AI analysis

    private boolean active = true;
    private boolean starred = false;

    @JsonProperty("phoneNumbers")
    public List<String> getPhoneNumbers() {
        return getAllPhones();
    }

    @JsonIgnore
    public List<String> getAllPhones() {
        List<String> result = new ArrayList<>();
        if (phone != null && !phone.isBlank()) {
            result.add(phone.trim());
        }
        if (phones != null && !phones.isBlank()) {
            for (String entry : phones.split(",")) {
                String trimmed = entry.trim();
                if (!trimmed.isEmpty() && !result.contains(trimmed)) {
                    result.add(trimmed);
                }
            }
        }
        return result;
    }

    public void setPhoneNumbers(List<String> numbers) {
        List<String> cleaned = new ArrayList<>();
        if (numbers != null) {
            for (String number : numbers) {
                if (number != null) {
                    String trimmed = number.trim();
                    if (trimmed.isEmpty() || PhoneNumberUtils.looksLikeWhatsAppLid(trimmed)) {
                        continue;
                    }
                    if (PhoneNumberUtils.looksLikeRealPhone(trimmed)) {
                        trimmed = PhoneNumberUtils.digitsOnly(trimmed);
                    }
                    if (!cleaned.contains(trimmed)) {
                        cleaned.add(trimmed);
                    }
                }
            }
        }
        phone = cleaned.isEmpty() ? null : cleaned.get(0);
        phones = cleaned.size() > 1
            ? String.join(",", cleaned.subList(1, cleaned.size()))
            : null;
    }

    public boolean matchesPhone(String rawPhone) {
        String normalized = normalizePhone(rawPhone);
        if (normalized == null || normalized.length() < 10) {
            return false;
        }
        for (String contactPhone : getAllPhones()) {
            String contactNormalized = normalizePhone(contactPhone);
            if (contactNormalized != null && contactNormalized.length() >= 10
                    && contactNormalized.equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public boolean matchesPhoneSuffix(String rawPhone) {
        String normalized = normalizePhone(rawPhone);
        if (normalized == null || normalized.length() < 10) {
            return false;
        }
        String suffix = normalized.substring(Math.max(0, normalized.length() - 10));
        for (String contactPhone : getAllPhones()) {
            String contactNormalized = normalizePhone(contactPhone);
            if (contactNormalized != null && contactNormalized.length() >= 10
                    && contactNormalized.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    public void addPhoneIfMissing(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank() || PhoneNumberUtils.looksLikeWhatsAppLid(rawPhone)) {
            return;
        }
        String trimmed = PhoneNumberUtils.looksLikeRealPhone(rawPhone)
            ? PhoneNumberUtils.digitsOnly(rawPhone)
            : rawPhone.trim();
        if (matchesPhone(trimmed)) {
            return;
        }
        if (phone == null || phone.isBlank()) {
            phone = trimmed;
            return;
        }
        Set<String> extras = new LinkedHashSet<>();
        if (phones != null && !phones.isBlank()) {
            for (String entry : phones.split(",")) {
                String extra = entry.trim();
                if (!extra.isEmpty()) {
                    extras.add(extra);
                }
            }
        }
        extras.add(trimmed);
        phones = String.join(",", extras);
    }

    // Helper: does this contact have a specific tag?
    public boolean hasTag(String tag) {
        if (tags == null) return false;
        return List.of(tags.split(",")).stream()
            .map(String::trim)
            .anyMatch(t -> t.equalsIgnoreCase(tag));
    }

    private static String normalizePhone(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("\\D", "");
        if (digits.startsWith("880") && digits.length() > 10) {
            return digits;
        }
        return digits.replaceFirst("^\\+", "");
    }
}
