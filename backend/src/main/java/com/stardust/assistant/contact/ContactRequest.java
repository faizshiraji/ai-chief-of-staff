package com.stardust.assistant.contact;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

@Data
public class ContactRequest {
    private String name;
    private String email;
    private String phone;
    private String phones;
    private List<String> phoneNumbers;
    private int priority = 3;
    private String role;
    private String relationship;
    private String tags;
    private String analysisNotes;
    private Boolean active;
    private Boolean starred;

    public List<String> resolvedPhoneNumbers() {
        if (phoneNumbers != null && !phoneNumbers.isEmpty()) {
            List<String> cleaned = new ArrayList<>();
            for (String number : phoneNumbers) {
                if (number != null) {
                    String trimmed = number.trim();
                    if (!trimmed.isEmpty() && !cleaned.contains(trimmed)) {
                        cleaned.add(trimmed);
                    }
                }
            }
            return cleaned;
        }
        List<String> cleaned = new ArrayList<>();
        if (phone != null && !phone.isBlank()) {
            cleaned.add(phone.trim());
        }
        if (phones != null && !phones.isBlank()) {
            for (String entry : phones.split(",")) {
                String trimmed = entry.trim();
                if (!trimmed.isEmpty() && !cleaned.contains(trimmed)) {
                    cleaned.add(trimmed);
                }
            }
        }
        return cleaned;
    }
}
