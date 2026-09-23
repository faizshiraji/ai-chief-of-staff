package com.stardust.assistant.connector.jira;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "jira_issues")
@Data
public class JiraIssue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String issueKey;

    private String issueId;
    private String projectKey;
    private String summary;
    private String status;
    private String statusCategory;
    private String priority;
    private String issueType;

    private String assigneeAccountId;
    private String assigneeEmail;
    private String assigneeDisplayName;
    private Long assigneeContactId;

    private LocalDate dueDate;
    private LocalDateTime jiraCreatedAt;
    private LocalDateTime jiraUpdatedAt;
    private LocalDateTime lastCommentAt;

    @Column(columnDefinition = "TEXT")
    private String lastCommentPreview;

    private String jiraUrl;
    private Long taskId;
    private LocalDateTime syncedAt;

    public boolean isDone() {
        return statusCategory != null && "done".equalsIgnoreCase(statusCategory);
    }
}
