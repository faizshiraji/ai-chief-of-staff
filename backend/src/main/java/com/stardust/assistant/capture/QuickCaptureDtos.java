package com.stardust.assistant.capture;

import com.stardust.assistant.calendar.CalendarEventType;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class QuickCaptureDtos {

    private QuickCaptureDtos() {}

    @Data
    public static class ParseRequest {
        private String text;
    }

    @Data
    public static class ProposedNote {
        private String title;
        private String content;
        private Long contactId;
        private String contactName;
    }

    @Data
    public static class ProposedTask {
        private String title;
        private String actionDetail;
        private String urgency;
        private LocalDateTime reminderAt;
        private String reminderLabel;
        private Long contactId;
    }

    @Data
    public static class ProposedCalendar {
        private String title;
        private String description;
        private String location;
        private LocalDateTime startAt;
        private LocalDateTime endAt;
        private Boolean allDay;
        private CalendarEventType eventType;
        private Long contactId;
    }

    @Data
    public static class ParseResponse {
        private String input;
        private String parseStatus;
        private String message;
        private ProposedNote note;
        private ProposedTask task;
        private ProposedCalendar calendar;
        private Long matchedContactId;
        private String matchedContactName;
    }

    @Data
    public static class ApplyRequest {
        private boolean createNote = true;
        private boolean createTask = true;
        private boolean createCalendar = true;
        private ProposedNote note;
        private ProposedTask task;
        private ProposedCalendar calendar;
    }

    @Data
    public static class ApplyResponse {
        private Long noteId;
        private Long taskId;
        private Long calendarEventId;
        private List<String> created = new ArrayList<>();
    }
}
