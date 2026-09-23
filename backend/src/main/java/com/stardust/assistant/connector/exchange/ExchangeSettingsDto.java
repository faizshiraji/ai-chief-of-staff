package com.stardust.assistant.connector.exchange;

import lombok.Data;

@Data
public class ExchangeSettingsDto {
    private String email;
    private String username;
    private String connectionType;
    private String exchangeServer;
    private String imapHost;
    private int imapPort;
    private boolean useSsl;
    private String domain;
    private boolean enabled;
    private boolean passwordSet;
    private boolean connected;
    private String lastError;
    private String calendarLastSyncAt;
    private String calendarLastError;
}
