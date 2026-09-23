package com.stardust.assistant.task;

import com.stardust.assistant.calendar.CalendarAttendeeRequest;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ConvertTaskRequest {
    private TaskActionType actionType;

    private LocalDateTime reminderAt;
    private String reminderLabel;

    private String calendarTitle;
    private String description;
    private String location;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer reminderMinutes;
    private List<CalendarAttendeeRequest> attendees = new ArrayList<>();

    private Long delegateContactId;
    private String delegateMessage;

    private String draftBody;
    private String draftSubject;
}
