package com.stardust.assistant.briefing;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarTaskService;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.connector.jira.JiraFollowUpService;
import com.stardust.assistant.connector.jira.JiraIssue;
import com.stardust.assistant.draft.OutboundDraftService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class MorningBriefingService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final Pattern ACTION_KEYWORDS = Pattern.compile(
        "(?i)\\b(follow[ -]?up|action|deadline|must|urgent|remind|pending)\\b"
    );

    private final CalendarEventRepository calendarEventRepository;
    private final TaskRepository taskRepository;
    private final NoteRepository noteRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final WhatsAppMessageRepository whatsAppMessageRepository;
    private final CalendarTaskService calendarTaskService;
    private final OutboundDraftService outboundDraftService;
    private final JiraFollowUpService jiraFollowUpService;

    public String buildBriefing() {
        calendarTaskService.ensureTasksForUpcomingEvents();

        List<String> sections = new ArrayList<>();
        sections.add("☀️ Good morning — your Chief of Staff briefing");
        sections.add("Date: " + LocalDate.now());

        sections.add(buildCalendarSection());
        sections.add(buildTasksSection());
        sections.add(buildJiraSection());
        sections.add(buildInboxSection());
        sections.add(buildNotesSection());

        return String.join("\n\n", sections);
    }

    public void sendBriefing() {
        String body = buildBriefing();
        outboundDraftService.saveBriefingDraft(body);
        log.info("Morning briefing saved as draft ({} chars) — not sent automatically", body.length());
    }

    private String buildCalendarSection() {
        LocalDateTime from = LocalDate.now().atStartOfDay();
        LocalDateTime to = LocalDate.now().atTime(LocalTime.MAX);
        List<CalendarEvent> today = calendarEventRepository.findInRange(from, to, null, null);

        if (today.isEmpty()) return "📅 Calendar today: No events scheduled.";

        StringBuilder sb = new StringBuilder("📅 Calendar today (" + today.size() + "):");
        for (CalendarEvent e : today) {
            String time = e.isAllDay() ? "All day" : e.getStartAt().format(TIME_FMT);
            sb.append("\n  • ").append(time).append(" — ").append(e.getTitle());
            if (e.getLocation() != null && !e.getLocation().isBlank()) {
                sb.append(" (").append(e.getLocation()).append(")");
            }
        }
        return sb.toString();
    }

    private String buildTasksSection() {
        List<Task> pending = taskRepository.findByStatusOrderByCreatedAtDesc("PENDING");
        List<Task> overdue = taskRepository.findByReminderAtBeforeAndReminderSentFalseAndStatusIn(
            LocalDateTime.now(), List.of("PENDING", "APPROVED", "SENT"));

        StringBuilder sb = new StringBuilder("✅ Tasks: " + pending.size() + " pending");
        if (!overdue.isEmpty()) {
            sb.append(", ").append(overdue.size()).append(" overdue reminders");
        }
        int shown = 0;
        for (Task t : pending) {
            if (shown++ >= 5) break;
            sb.append("\n  • ").append(t.getTitle());
        }
        if (pending.size() > 5) sb.append("\n  … and ").append(pending.size() - 5).append(" more");
        return sb.toString();
    }

    private String buildJiraSection() {
        List<JiraIssue> mine = jiraFollowUpService.findMyOpenIssues();
        List<JiraFollowUpService.TeamFollowUpGroup> team = jiraFollowUpService.findTeamFollowUpGroups();

        if (mine.isEmpty() && team.isEmpty()) {
            return "🎯 Jira: No open issues synced (configure in Connections).";
        }

        StringBuilder sb = new StringBuilder("🎯 Jira");
        if (!mine.isEmpty()) {
            sb.append("\n  My open issues (").append(mine.size()).append("):");
            int shown = 0;
            for (JiraIssue issue : mine) {
                if (shown++ >= 5) break;
                sb.append("\n  • ").append(issue.getIssueKey()).append(" — ")
                    .append(truncate(issue.getSummary(), 60));
            }
            if (mine.size() > 5) sb.append("\n  … and ").append(mine.size() - 5).append(" more");
        }

        if (!team.isEmpty()) {
            sb.append("\n  Team follow-ups:");
            for (JiraFollowUpService.TeamFollowUpGroup group : team) {
                String keys = group.issues().stream()
                    .limit(4)
                    .map(JiraIssue::getIssueKey)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
                sb.append("\n  • ").append(group.assigneeName());
                if (group.staleCount() > 0) sb.append(" — ").append(group.staleCount()).append(" stale");
                if (group.dueCount() > 0) sb.append(", ").append(group.dueCount()).append(" due");
                if (!keys.isEmpty()) sb.append(": ").append(keys);
            }
        }
        return sb.toString();
    }

    private String buildInboxSection() {
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        List<String> items = new ArrayList<>();

        for (EmailMessageRecord m : emailMessageRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
            if (isHighOrMedium(m.getUrgency())) {
                items.add("Email: " + (m.getSenderName() != null ? m.getSenderName() : m.getSenderEmail())
                    + " — " + truncate(m.getSummary() != null ? m.getSummary() : m.getSubject(), 60));
            }
            if (items.size() >= 5) break;
        }

        if (items.size() < 5) {
            for (WhatsAppMessageRecord m : whatsAppMessageRepository.findTop100ByOrderByIngestedAtDesc()) {
                if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
                if (isHighOrMedium(m.getUrgency())) {
                    items.add("WhatsApp: " + (m.getSenderName() != null ? m.getSenderName() : m.getSenderPhone())
                        + " — " + truncate(m.getSummary(), 60));
                }
                if (items.size() >= 5) break;
            }
        }

        if (items.isEmpty()) return "📥 Inbox (24h): No HIGH/MEDIUM messages.";
        return "📥 Inbox highlights (24h):\n  • " + String.join("\n  • ", items);
    }

    private String buildNotesSection() {
        List<String> lines = new ArrayList<>();
        Instant cutoff = Instant.now().minus(14, ChronoUnit.DAYS);
        for (Note n : noteRepository.findTop50ByOrderByCreatedAtDesc()) {
            String text = (n.getTitle() != null ? n.getTitle() : "") + " " + (n.getContent() != null ? n.getContent() : "");
            if (!ACTION_KEYWORDS.matcher(text).find()) continue;
            if (n.getCreatedAt() != null && n.getCreatedAt().isBefore(cutoff)) continue;
            lines.add(truncate(n.getTitle() != null ? n.getTitle() : "Note", 50) + ": "
                + truncate(n.getContent(), 80));
            if (lines.size() >= 4) break;
        }

        if (lines.isEmpty()) return "📝 Follow-up notes: None flagged.";
        return "📝 Follow-up notes:\n  • " + String.join("\n  • ", lines);
    }

    private static boolean isHighOrMedium(String urgency) {
        if (urgency == null) return false;
        String u = urgency.toUpperCase(Locale.ROOT);
        return "HIGH".equals(u) || "MEDIUM".equals(u);
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
