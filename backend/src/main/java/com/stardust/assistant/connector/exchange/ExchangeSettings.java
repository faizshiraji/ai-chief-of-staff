package com.stardust.assistant.connector.exchange;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "exchange_settings")
@Data
public class ExchangeSettings {

    @Id
    private Long id = 1L;

    /** Email address — e.g. faiz.shiraji@cg-bd.com */
    private String email;

    /** Login username — often same as email (macOS Mail: Username and Password) */
    private String username;

    private String password;

    /** EWS or IMAP — default EWS matches macOS "Microsoft Exchange" */
    private String connectionType = "EWS";

    /** Exchange server host or EWS URL — leave blank for autodiscover */
    private String exchangeServer;

    /** IMAP fallback settings */
    private String imapHost;
    private int imapPort = 993;
    private boolean useSsl = true;
    private String domain;

    private boolean enabled = false;

    private LocalDateTime lastSuccessAt;
    private String lastError;

    private LocalDateTime calendarLastSyncAt;
    private String calendarLastError;

    public String loginUsername() {
        if (username != null && !username.isBlank()) return username;
        return email;
    }
}
