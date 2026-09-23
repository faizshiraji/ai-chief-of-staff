package com.stardust.assistant.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class IncomingMessage {
    private String source;        // "exchange" | "whatsapp"
    private String senderEmail;
    private String senderPhone;
    private String senderName;
    private String subject;
    private String content;
    private String rawId;
    private boolean hasMedia;
    private String chatId;
    private Boolean isGroup;
    private LocalDateTime receivedAt;
    /** INBOX | SENT — email only */
    private String folder;
    /** INBOUND | OUTBOUND — email only */
    private String direction;
    /** Comma-separated lowercase To addresses — email only */
    private String toEmails;
}
