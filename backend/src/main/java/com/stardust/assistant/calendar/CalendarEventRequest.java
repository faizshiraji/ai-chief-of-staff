package com.stardust.assistant.calendar;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CalendarEventRequest {
    private String title;
    private String description;
    private String location;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Boolean allDay;
    private CalendarEventType eventType;
    private Long contactId;
    private Integer reminderMinutes;
}
