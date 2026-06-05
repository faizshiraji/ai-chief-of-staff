package com.stardust.assistant.message;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "whatsapp_messages", indexes = {
    @Index(name = "idx_wa_received", columnList = "receivedAt"),
    @Index(name = "idx_wa_urgency", columnList = "urgency"),
    @Index(name = "idx_wa_phone", columnList = "senderPhone")
})
@Data
public class WhatsAppMessageRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 512)
    private String externalId;

    private String senderPhone;
    private String senderName;

    @Column(columnDefinition = "TEXT")
    private String bodyText;

    private int bodyLength;
    private int wordCount;
    private boolean hasMedia;

    private LocalDateTime receivedAt;
    private LocalDateTime ingestedAt;
    private LocalDateTime analyzedAt;

    private int hourOfDay;
    private int dayOfWeek;

    private Long contactId;
    private int senderPriority;

    private String urgency;
    private String suggestedAction;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(columnDefinition = "TEXT")
    private String actionDetail;

    @Column(columnDefinition = "TEXT")
    private String draftReply;

    private Long delegateContactId;
    private String delegateName;

    @Column(columnDefinition = "TEXT")
    private String delegateMessage;

    private int reminderMinutes;
    private String reminderLabel;

    private String modelUsed;
    private int inputTokens;
    private int outputTokens;
    private int cacheReadTokens;
    private BigDecimal estimatedCostUsd;
    private long processingLatencyMs;

    private String analysisStatus;

    private String senderMatchReason;

    @Column(columnDefinition = "TEXT")
    private String decisionRationale;

    @Column(columnDefinition = "TEXT")
    private String fullAnalysisJson;
}
