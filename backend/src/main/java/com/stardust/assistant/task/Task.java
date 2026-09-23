package com.stardust.assistant.task;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "tasks")
@Data
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long messageRecordId;
    private String messageSource;
    private String title;
    @Column(columnDefinition = "TEXT")
    private String summary;
    @Column(columnDefinition = "TEXT")
    private String summaryBn;
    private String suggestedAction;
    @Column(columnDefinition = "TEXT")
    private String actionDetail;
    @Column(columnDefinition = "TEXT")
    private String actionDetailBn;
    private LocalDateTime sourceReceivedAt;
    private String urgency;

    @Column(nullable = false)
    private String status = "PENDING";

    private Long delegateContactId;
    @Column(columnDefinition = "TEXT")
    private String delegateMessage;

    private Long calendarEventId;

    private Long sourceContactId;
    private String sourceSenderName;
    private String sourceSenderIdentifier;
    private String senderMatchReason;

    @Column(columnDefinition = "TEXT")
    private String decisionRationale;

    private LocalDateTime reminderAt;
    private String reminderLabel;
    private boolean reminderSent;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime approvedAt;
    private LocalDateTime completedAt;

    private String actionType;
    private LocalDateTime convertedAt;

    private Long parentTaskId;

    private String jiraIssueKey;

    @Column(columnDefinition = "TEXT")
    private String outcomeSummary;
}
