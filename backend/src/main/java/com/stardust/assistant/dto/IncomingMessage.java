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
    private LocalDateTime receivedAt;
}
