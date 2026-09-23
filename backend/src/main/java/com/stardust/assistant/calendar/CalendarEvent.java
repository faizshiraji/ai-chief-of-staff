package com.stardust.assistant.calendar;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "calendar_events")
@Data
public class CalendarEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String description;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String minutes;

    private String location;

    @Column(nullable = false)
    private LocalDateTime startAt;

    private LocalDateTime endAt;

    @Column(nullable = false)
    private boolean allDay = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CalendarEventType eventType = CalendarEventType.MEETING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CalendarEventSource source = CalendarEventSource.MANUAL;

    private String externalId;

    private String mailboxEmail;

    private Long contactId;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<CalendarEventAttendee> attendees = new ArrayList<>();

    private Integer reminderMinutes;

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

    public boolean includesContact(Long id) {
        if (id == null) {
            return false;
        }
        if (id.equals(contactId)) {
            return true;
        }
        if (attendees == null) {
            return false;
        }
        return attendees.stream().anyMatch(a -> id.equals(a.getContactId()));
    }
}
