package com.stardust.assistant.calendar;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "calendar_event_attendees")
@Data
public class CalendarEventAttendee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    @JsonIgnore
    private CalendarEvent event;

    @Column(nullable = false)
    private Long contactId;

    private Integer priority;

    @Transient
    private String contactName;

    @Transient
    private String contactRole;
}
