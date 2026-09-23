package com.stardust.assistant.ai;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.note.MessageSource;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import com.stardust.assistant.task.TaskUpdate;
import com.stardust.assistant.task.TaskUpdateRepository;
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
    private final TaskUpdateRepository taskUpdateRepository;

    public String buildContext(Contact sender, Long messageRecordId, String messageSource) {
        return buildContext(sender, null, messageRecordId, messageSource);
    }

    public String buildContext(Contact sender, String senderDisplayName,
                               Long messageRecordId, String messageSource) {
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

        String handled = buildHandledTasksSection(sender, senderDisplayName);
        if (!handled.isBlank()) {
            sections.add("User already closed these (dismissed/completed — do NOT re-open unless genuinely new):\n" + handled);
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
            if (sender.getAnalysisNotes() != null && !sender.getAnalysisNotes().isBlank()) {
                String profile = sender.getAnalysisNotes().trim();
                if (profile.length() > 500) profile = profile.substring(0, 500) + "...";
                lines.add("- [Contact profile] " + profile);
            }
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
            boolean include = sender == null || e.includesContact(sender.getId());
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

    private String buildHandledTasksSection(Contact sender, String senderDisplayName) {
        List<String> lines = new ArrayList<>();
        List<String> statuses = List.of("DISMISSED", "COMPLETED");

        if (sender != null && sender.getId() != null) {
            for (Task t : taskRepository.findBySourceContactIdAndStatusInOrderByCreatedAtDesc(
                sender.getId(), statuses, PageRequest.of(0, 5))) {
                lines.add(formatHandledTask(t));
            }
        }

        String name = sender != null && sender.getName() != null && !sender.getName().isBlank()
            ? sender.getName()
            : senderDisplayName;
        if (name != null && !name.isBlank()) {
            for (Task t : taskRepository.findBySourceSenderNameIgnoreCaseAndStatusInOrderByCreatedAtDesc(
                name, statuses, PageRequest.of(0, 5))) {
                String line = formatHandledTask(t);
                if (!lines.contains(line)) lines.add(line);
            }
        }

        return String.join("\n", lines);
    }

    private String formatHandledTask(Task t) {
        String who = t.getSourceSenderName() != null ? t.getSourceSenderName() : "Unknown";
        String label = t.getSummaryBn() != null && !t.getSummaryBn().isBlank()
            ? t.getSummaryBn()
            : (t.getTitle() != null ? t.getTitle() : t.getSummary());
        StringBuilder line = new StringBuilder("- [")
            .append(t.getStatus())
            .append("] ")
            .append(who)
            .append(": ")
            .append(truncate(label, 100));
        if (t.getOutcomeSummary() != null && !t.getOutcomeSummary().isBlank()) {
            line.append(" | Outcome: ").append(truncate(t.getOutcomeSummary(), 120));
        } else {
            List<TaskUpdate> updates = taskUpdateRepository.findByTaskIdOrderByCreatedAtDesc(t.getId());
            for (TaskUpdate update : updates) {
                if (update.getContent() != null && !update.getContent().isBlank()) {
                    line.append(" | ").append(update.getUpdateType()).append(": ")
                        .append(truncate(update.getContent(), 120));
                    break;
                }
            }
        }
        return line.toString();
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
