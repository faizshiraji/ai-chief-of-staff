package com.stardust.assistant.ai;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.note.MessageSource;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalysisContextService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NoteRepository noteRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final TaskRepository taskRepository;

    public String buildContext(Contact sender, Long messageRecordId, String messageSource) {
        List<String> sections = new ArrayList<>();

        String notes = buildNotesSection(sender, messageRecordId, messageSource);
        if (!notes.isBlank()) {
            sections.add("User notes / meeting instructions:\n" + notes);
        }

        String calendar = buildCalendarSection(sender);
        if (!calendar.isBlank()) {
            sections.add("Upcoming calendar:\n" + calendar);
        }

        String tasks = buildPendingTasksSection();
        if (!tasks.isBlank()) {
            sections.add("Open pending tasks:\n" + tasks);
        }

        return sections.isEmpty() ? "" : "\n\n" + String.join("\n\n", sections) + "\n";
    }

    private String buildNotesSection(Contact sender, Long messageRecordId, String messageSource) {
        List<String> lines = new ArrayList<>();

        if (messageRecordId != null && messageSource != null) {
            MessageSource src = "whatsapp".equalsIgnoreCase(messageSource) ? MessageSource.WHATSAPP : MessageSource.EMAIL;
            for (Note n : noteRepository.findByMessageSourceAndMessageRecordIdOrderByCreatedAtDesc(
                src, messageRecordId, PageRequest.of(0, 3))) {
                lines.add(formatNote(n));
            }
        }

        if (sender != null) {
            for (Note n : noteRepository.findByContactIdOrderByCreatedAtDesc(sender.getId(), PageRequest.of(0, 3))) {
                String line = formatNote(n);
                if (!lines.contains(line)) lines.add(line);
            }
        }

        for (Note n : noteRepository.findByContactIdIsNullOrderByCreatedAtDesc(PageRequest.of(0, 2))) {
            lines.add("[Global] " + formatNote(n));
        }

        return String.join("\n", lines);
    }

    private String buildCalendarSection(Contact sender) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.atStartOfDay();
        LocalDateTime to = today.plusDays(7).atTime(LocalTime.MAX);

        List<CalendarEvent> events = calendarEventRepository.findInRange(from, to, null, null);
        List<String> lines = new ArrayList<>();

        for (CalendarEvent e : events) {
            boolean include = sender == null
                || e.getContactId() == null
                || e.getContactId().equals(sender.getId());
            if (!include) continue;

            String time = e.isAllDay()
                ? e.getStartAt().toLocalDate() + " (all day)"
                : e.getStartAt().format(TIME_FMT);
            String loc = e.getLocation() != null ? " @ " + e.getLocation() : "";
            lines.add("- " + time + ": " + e.getTitle() + loc);
            if (lines.size() >= 5) break;
        }

        return String.join("\n", lines);
    }

    private String buildPendingTasksSection() {
        List<Task> pending = taskRepository.findByStatusOrderByCreatedAtDesc("PENDING");
        List<String> lines = new ArrayList<>();
        for (Task t : pending) {
            if (lines.size() >= 3) break;
            String reminder = t.getReminderAt() != null ? " (reminder " + t.getReminderAt().format(TIME_FMT) + ")" : "";
            String who = t.getSourceSenderName() != null && !t.getSourceSenderName().isBlank()
                ? t.getSourceSenderName()
                : "Unknown sender";
            String label = t.getReminderLabel() != null && !t.getReminderLabel().isBlank()
                ? t.getReminderLabel()
                : truncate(t.getTitle(), 80);
            lines.add("- [" + who + "] " + label + reminder);
        }
        return String.join("\n", lines);
    }

    private static String formatNote(Note n) {
        String header = n.getTitle() != null && !n.getTitle().isBlank() ? n.getTitle().trim() + ": " : "";
        String content = n.getContent() != null ? n.getContent().trim() : "";
        if (content.length() > 250) content = content.substring(0, 250) + "...";
        return "- " + header + content;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
