package com.stardust.assistant.message;

import com.stardust.assistant.dto.IncomingMessage;

public final class MailDirection {

    public static final String INBOUND = "INBOUND";
    public static final String OUTBOUND = "OUTBOUND";

    private MailDirection() {}

    public static boolean isOutbound(IncomingMessage message) {
        if (message == null) return false;
        if (OUTBOUND.equalsIgnoreCase(message.getDirection())) return true;
        return MailFolder.isSent(message.getFolder());
    }

    public static boolean isOutbound(String direction, String folder) {
        if (OUTBOUND.equalsIgnoreCase(direction)) return true;
        return MailFolder.isSent(folder);
    }

    public static String normalize(String direction) {
        return OUTBOUND.equalsIgnoreCase(direction) ? OUTBOUND : INBOUND;
    }

    /** First address from a comma-separated to_emails list. */
    public static String primaryTo(String toEmails) {
        if (toEmails == null || toEmails.isBlank()) return null;
        String first = toEmails.split(",")[0].trim();
        return first.isEmpty() ? null : first.toLowerCase();
    }
}
