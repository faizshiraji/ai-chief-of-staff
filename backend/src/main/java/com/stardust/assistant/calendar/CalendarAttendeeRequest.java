package com.stardust.assistant.calendar;

import lombok.Data;

@Data
public class CalendarAttendeeRequest {
    private Long contactId;
    private Integer priority;
}
