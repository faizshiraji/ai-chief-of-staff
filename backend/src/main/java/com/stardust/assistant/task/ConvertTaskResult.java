package com.stardust.assistant.task;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.draft.OutboundDraft;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ConvertTaskResult {
    private Task task;
    private CalendarEvent calendarEvent;
    private List<OutboundDraft> drafts = new ArrayList<>();
}
