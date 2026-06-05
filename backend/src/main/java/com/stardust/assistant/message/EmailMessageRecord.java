package com.stardust.assistant.message;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_messages", indexes = {
    @Index(name = "idx_email_received", columnList = "receivedAt"),
    @Index(name = "idx_email_urgency", columnList = "urgency"),
    @Index(name = "idx_email_sender", columnList = "senderEmail")
})
@Data
public class EmailMessageRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 512)
    private String externalId;

    private String senderEmail;
    private String senderName;
    private String subject;

    @Column(columnDefinition = "TEXT")
    private String bodyText;

    private int bodyLength;
    private int wordCount;

    private LocalDateTime receivedAt;
    private LocalDateTime ingestedAt;
    private LocalDateTime analyzedAt;

    /** DS: temporal features */
    private int hourOfDay;
    private int dayOfWeek;

    /** Matched contact */
    private Long contactId;
    private int senderPriority;

    /** AI analysis */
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

    /** DS: model & cost metrics */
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
