package com.stardust.assistant.connector.exchange;

import lombok.Data;

@Data
public class ExchangeSettingsRequest {
    private String email;
    private String username;
    /** Leave blank to keep existing password */
    private String password;
    /** EWS or IMAP */
    private String connectionType = "EWS";
    /** Exchange server — blank = autodiscover (like macOS Mail) */
    private String exchangeServer;
    /** IMAP fallback */
    private String imapHost;
    private int imapPort = 993;
    private boolean useSsl = true;
    private String domain;
    private boolean enabled = true;
}
