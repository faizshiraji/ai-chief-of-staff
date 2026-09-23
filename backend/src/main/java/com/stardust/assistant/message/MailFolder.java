package com.stardust.assistant.message;

public final class MailFolder {

    public static final String INBOX = "INBOX";
    public static final String SENT = "SENT";

    private MailFolder() {}

    public static boolean isSent(String folder) {
        return SENT.equalsIgnoreCase(folder);
    }

    public static String normalize(String folder) {
        return isSent(folder) ? SENT : INBOX;
    }
}
