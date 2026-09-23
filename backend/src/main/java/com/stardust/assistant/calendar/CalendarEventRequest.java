package com.stardust.assistant.calendar;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class CalendarEventRequest {
    private String title;
    private String description;
    private String agenda;
    private String minutes;
    private String location;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Boolean allDay;
    private CalendarEventType eventType;
    private Long contactId;
    private List<CalendarAttendeeRequest> attendees = new ArrayList<>();
    private Integer reminderMinutes;
}
