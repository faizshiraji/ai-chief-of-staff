package com.stardust.assistant.teamfollowup;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "team_follow_up_items")
@Data
public class TeamFollowUpItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long contactId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TeamGroupType groupType;

    @Column(nullable = false, length = 512)
    private String title;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FollowUpActionType actionType = FollowUpActionType.DISCUSSION;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FollowUpItemStatus status = FollowUpItemStatus.OPEN;

    private LocalDateTime dueAt;

    private Long calendarEventId;

    @Column(nullable = false)
    private int sortOrder = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
