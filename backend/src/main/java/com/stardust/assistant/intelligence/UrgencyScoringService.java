package com.stardust.assistant.intelligence;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.memory.ContactMemoryRepository;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UrgencyScoringService {

    private static final Pattern URGENCY_KEYWORDS = Pattern.compile(
        "(?i)\\b(urgent|asap|immediately|deadline|by (today|tomorrow|monday|tuesday|wednesday|thursday|friday)|eod|end of day)\\b"
    );
    private static final Pattern APPROVAL_KEYWORDS = Pattern.compile(
        "(?i)\\b(waiting for your approval|need your approval|pending your approval|awaiting approval)\\b"
    );

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final NoteRepository noteRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final ContactMemoryRepository contactMemoryRepository;

    public record UrgencyAdjustment(String adjustedUrgency, List<String> signals) {}

    public UrgencyAdjustment adjust(AiAnalysisResult analysis, Contact sender, IncomingMessage message) {
        String base = analysis.getUrgency() != null ? analysis.getUrgency().toUpperCase(Locale.ROOT) : "MEDIUM";
        int score = urgencyScore(base);
        List<String> signals = new ArrayList<>();

        String text = ((message.getSubject() != null ? message.getSubject() : "") + " "
            + (message.getContent() != null ? message.getContent() : "")).trim();

        if (URGENCY_KEYWORDS.matcher(text).find()) {
            score += 2;
            signals.add("deadline_keywords");
        }

        if (sender != null && hasApprovalNote(sender.getId())) {
            score += 2;
            signals.add("approval_note");
        }

        if (sender != null && hasCalendarToday(sender.getId())) {
            score += 1;
            signals.add("calendar_today");
        }

        if (countRecentUnreplied(sender, message) >= 3) {
            score += 2;
            signals.add("repeat_sender_3x");
        }

        if (sender != null) {
            var memory = contactMemoryRepository.findByContactId(sender.getId());
            if (memory.isPresent() && memory.get().getHighUrgencyCount() >= 2 && "MEDIUM".equals(base)) {
                score += 1;
                signals.add("frequent_high_urgency_contact");
            }
        }

        String adjusted = score >= 4 ? "HIGH" : score >= 2 ? bump(base) : base;
        if (!adjusted.equals(base)) {
            analysis.setUrgency(adjusted);
        }
        return new UrgencyAdjustment(adjusted, signals);
    }

    private boolean hasApprovalNote(Long contactId) {
        for (Note n : noteRepository.findByContactIdOrderByCreatedAtDesc(contactId, PageRequest.of(0, 5))) {
            String text = (n.getTitle() != null ? n.getTitle() : "") + " " + (n.getContent() != null ? n.getContent() : "");
            if (APPROVAL_KEYWORDS.matcher(text).find()) return true;
        }
        return false;
    }

    private boolean hasCalendarToday(Long contactId) {
        LocalDateTime from = LocalDate.now().atStartOfDay();
        LocalDateTime to = LocalDate.now().atTime(LocalTime.MAX);
        return calendarEventRepository.findInRange(from, to, null, null).stream()
            .anyMatch(e -> contactId.equals(e.getContactId()));
    }

    private int countRecentUnreplied(Contact sender, IncomingMessage current) {
        if (sender == null) return 0;
        LocalDateTime since = LocalDateTime.now().minusHours(48);
        int count = 0;

        for (EmailMessageRecord m : emailRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
            if (sender.getEmail() != null && sender.getEmail().equalsIgnoreCase(m.getSenderEmail())) count++;
            if (count >= 3) return count;
        }
        for (WhatsAppMessageRecord m : whatsAppRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (m.getIngestedAt() != null && m.getIngestedAt().isBefore(since)) break;
            if (sender.getPhone() != null && sender.getPhone().equals(m.getSenderPhone())) count++;
            if (count >= 3) return count;
        }
        return count;
    }

    private static int urgencyScore(String urgency) {
        return switch (urgency) {
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            default -> 1;
        };
    }

    private static String bump(String urgency) {
        if ("LOW".equals(urgency)) return "MEDIUM";
        if ("MEDIUM".equals(urgency)) return "HIGH";
        return urgency;
    }
}
