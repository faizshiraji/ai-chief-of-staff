package com.stardust.assistant.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AiAnalysisResult {

    private Long recordId;

    private String urgency;
    private String suggestedAction;
    private String summary;
    private String summaryBn;
    private String actionDetail;
    private String actionDetailBn;
    private String draftReply;
    private int reminderMinutes;
    private String reminderLabel;
    private String modelUsed;

    private Long delegateContactId;
    private String delegateName;
    private String delegateMessage;

    /** DS / analytics fields */
    private Long contactId;
    private int senderPriority;
    private String senderMatchReason;
    private String sourceSenderName;
    private String sourceSenderIdentifier;
    private String aiRationale;
    private String decisionRationale;
    private int inputTokens;
    private int outputTokens;
    private int cacheReadTokens;
    private BigDecimal estimatedCostUsd;
    private long processingLatencyMs;
    private String analysisStatus;
    private String lastError;
    private String projectHint;

    /** Phase 7 routing attribution (persisted on message rows) */
    private String routedTo;
    private String mlUrgency;
    private String mlAction;
    private BigDecimal mlConfidence;
    private String mlModelVersion;
    private String skipReason;

    private IncomingMessage originalMessage;

    public boolean isAutoTaskEligible() {
        return "HIGH".equals(urgency) &&
            (suggestedAction != null && (suggestedAction.contains("DELEGATE") || suggestedAction.contains("TASK")));
    }

    public static AiAnalysisResult fallback(IncomingMessage msg) {
        AiAnalysisResult r = new AiAnalysisResult();
        r.setUrgency("MEDIUM");
        r.setSuggestedAction("REPLY");
        r.setSummary("New message from " + msg.getSenderName());
        r.setActionDetail("Review this message manually.");
        r.setReminderMinutes(240);
        r.setReminderLabel("Review message");
        r.setModelUsed("fallback");
        r.setAnalysisStatus(com.stardust.assistant.ai.AnalysisStatus.FALLBACK);
        return r;
    }
}
