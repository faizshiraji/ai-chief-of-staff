package com.stardust.assistant.intelligence;

import com.stardust.assistant.contact.Contact;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class SenderMatchResult {
    private Contact contact;
    private String matchReason;
    private BigDecimal confidence;
    private boolean autoLink;

    public static SenderMatchResult matched(Contact contact, String reason, BigDecimal confidence, boolean autoLink) {
        SenderMatchResult result = new SenderMatchResult();
        result.setContact(contact);
        result.setMatchReason(reason);
        result.setConfidence(confidence);
        result.setAutoLink(autoLink);
        return result;
    }

    public static SenderMatchResult none(String reason) {
        SenderMatchResult result = new SenderMatchResult();
        result.setMatchReason(reason);
        result.setConfidence(BigDecimal.ZERO);
        result.setAutoLink(false);
        return result;
    }
}
