package com.stardust.assistant.actioncenter;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarEventType;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.connector.jira.JiraFollowUpService;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import com.stardust.assistant.teamfollowup.TeamFollowUpService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ActionCenterService {

    private final TaskRepository taskRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final WhatsAppMessageRepository whatsAppMessageRepository;
    private final ContactRepository contactRepository;
    private final JiraFollowUpService jiraFollowUpService;
    private final TeamFollowUpService teamFollowUpService;

    public ActionCenterDto build() {
        ActionCenterDto dto = new ActionCenterDto();
        dto.setNeedsDecisionToday(buildNeedsDecision());
        dto.setWaitingOnOthers(buildWaitingOnOthers());
        dto.setDueReminders(buildDueReminders());
        dto.setWeekMeetings(buildWeekMeetings());
        dto.setTeamJiraFollowUps(jiraFollowUpService.buildActionItems());
        dto.setTeamFollowUps(teamFollowUpService.buildActionItems());

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("needsDecisionToday", dto.getNeedsDecisionToday().size());
        counts.put("waitingOnOthers", dto.getWaitingOnOthers().size());
        counts.put("dueReminders", dto.getDueReminders().size());
        counts.put("weekMeetings", dto.getWeekMeetings().size());
        counts.put("teamJiraFollowUps", dto.getTeamJiraFollowUps().size());
        counts.put("teamFollowUps", dto.getTeamFollowUps().size());
        dto.setCounts(counts);
        return dto;
    }

    private List<ActionItemDto> buildNeedsDecision() {
        List<ActionItemDto> items = new ArrayList<>();

        for (Task t : taskRepository.findByStatusInOrderByCreatedAtDesc(List.of("PENDING", "APPROVED"))) {
            ActionItemDto item = new ActionItemDto();
            item.setType("TASK");
            item.setId(t.getId());
            item.setTitle(t.getTitle());
            item.setSubtitle(t.getActionDetail());
            item.setUrgency(t.getUrgency());
            item.setStatus(t.getStatus());
            item.setRoute("/tasks");
            item.setTimestamp(t.getCreatedAt());
            items.add(item);
        }

        LocalDateTime since = LocalDate.now().atStartOfDay();
        for (EmailMessageRecord m : emailMessageRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
            if (!isHighOrMedium(m.getUrgency())) continue;
            if (hasResolvedTask(m.getId(), "EMAIL")) continue;

            ActionItemDto item = new ActionItemDto();
            item.setType("MESSAGE_EMAIL");
            item.setId(m.getId());
            item.setTitle(m.getSubject() != null ? m.getSubject() : "Email");
            item.setSubtitle(senderLabel(m.getSenderName(), m.getSenderEmail()) + " — " + truncate(m.getSummary(), 80));
            item.setUrgency(m.getUrgency());
            item.setStatus("REVIEW");
            item.setRoute("/inbox");
            item.setTimestamp(m.getIngestedAt());
            items.add(item);
            if (items.size() >= 30) return items;
        }

        for (WhatsAppMessageRecord m : whatsAppMessageRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
            if (!isHighOrMedium(m.getUrgency())) continue;
            if (hasResolvedTask(m.getId(), "WHATSAPP")) continue;

            ActionItemDto item = new ActionItemDto();
            item.setType("MESSAGE_WHATSAPP");
            item.setId(m.getId());
            item.setTitle("WhatsApp");
            item.setSubtitle(senderLabel(m.getSenderName(), m.getSenderPhone()) + " — " + truncate(m.getSummary(), 80));
            item.setUrgency(m.getUrgency());
            item.setStatus("REVIEW");
            item.setRoute("/inbox");
            item.setTimestamp(m.getIngestedAt());
            items.add(item);
            if (items.size() >= 30) return items;
        }

        return items;
    }

    private List<ActionItemDto> buildWaitingOnOthers() {
        List<ActionItemDto> items = new ArrayList<>();
        for (Task t : taskRepository.findByStatusInOrderByCreatedAtDesc(List.of("SENT", "DELIVERY_PENDING"))) {
            ActionItemDto item = new ActionItemDto();
            item.setType("TASK");
            item.setId(t.getId());
            item.setTitle(t.getTitle());
            item.setSubtitle(delegateSubtitle(t));
            item.setUrgency(t.getUrgency());
            item.setStatus(t.getStatus());
            item.setRoute("/tasks");
            item.setTimestamp(t.getApprovedAt() != null ? t.getApprovedAt() : t.getCreatedAt());
            items.add(item);
        }
        return items;
    }

    private List<ActionItemDto> buildDueReminders() {
        List<ActionItemDto> items = new ArrayList<>();
        List<Task> due = taskRepository.findByReminderAtBeforeAndReminderSentFalseAndStatusIn(
            LocalDateTime.now(), List.of("PENDING", "APPROVED", "SENT"));

        for (Task t : due) {
            ActionItemDto item = new ActionItemDto();
            item.setType("REMINDER");
            item.setId(t.getId());
            item.setTitle(t.getReminderLabel() != null ? t.getReminderLabel() : t.getTitle());
            item.setSubtitle(t.getTitle());
            item.setUrgency(t.getUrgency());
            item.setStatus(t.getStatus());
            item.setRoute("/tasks");
            item.setTimestamp(t.getReminderAt());
            items.add(item);
        }

        items.addAll(teamFollowUpService.buildDueReminderItems());
        return items;
    }

    private List<ActionItemDto> buildWeekMeetings() {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);

        List<CalendarEvent> events = calendarEventRepository.findInRange(
            weekStart.atStartOfDay(),
            weekEnd.atTime(LocalTime.MAX),
            CalendarEventType.MEETING,
            null
        );

        List<ActionItemDto> items = new ArrayList<>();
        for (CalendarEvent e : events) {
            ActionItemDto item = new ActionItemDto();
            item.setType("CALENDAR");
            item.setId(e.getId());
            item.setTitle(e.getTitle());
            item.setSubtitle(meetingSubtitle(e));
            item.setStatus("SCHEDULED");
            item.setRoute("/calendar");
            item.setTimestamp(e.getStartAt());
            items.add(item);
        }
        return items;
    }

    private boolean hasResolvedTask(Long recordId, String source) {
        Optional<Task> task = taskRepository.findByMessageRecordIdAndMessageSource(recordId, source);
        if (task.isEmpty()) return false;
        String status = task.get().getStatus();
        return "COMPLETED".equals(status) || "DISMISSED".equals(status) || "SENT".equals(status);
    }

    private String delegateSubtitle(Task t) {
        if (t.getDelegateContactId() == null) {
            return t.getActionDetail() != null ? truncate(t.getActionDetail(), 100) : "Delegated";
        }
        return contactRepository.findById(t.getDelegateContactId())
            .map(Contact::getName)
            .orElse("Delegate") + " — waiting for response";
    }

    private static String meetingSubtitle(CalendarEvent e) {
        String time = e.isAllDay() ? "All day" : e.getStartAt().toLocalTime().toString().substring(0, 5);
        if (e.getLocation() != null && !e.getLocation().isBlank()) {
            return time + " · " + e.getLocation();
        }
        return time;
    }

    private static boolean isHighOrMedium(String urgency) {
        if (urgency == null) return false;
        String u = urgency.toUpperCase(Locale.ROOT);
        return "HIGH".equals(u) || "MEDIUM".equals(u);
    }

    private static String senderLabel(String name, String fallback) {
        if (name != null && !name.isBlank()) return name;
        return fallback != null ? fallback : "Unknown";
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
