package com.stardust.assistant.calendar;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.draft.*;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MeetingPrepService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CalendarEventRepository calendarRepository;
    private final OutboundDraftRepository draftRepository;
    private final NoteRepository noteRepository;
    private final ContactRepository contactRepository;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;

    @Transactional
    public int ensurePrepDrafts(int minutesBefore) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowEnd = now.plusMinutes(minutesBefore);
        List<CalendarEvent> upcoming = calendarRepository.findInRange(now, windowEnd, null, null);

        int created = 0;
        for (CalendarEvent event : upcoming) {
            if (draftRepository.findFirstByCalendarEventIdAndDraftTypeAndStatusIn(
                event.getId(), DraftType.MEETING_PREP,
                Arrays.asList(DraftStatus.DRAFT, DraftStatus.READY)).isPresent()) {
                continue;
            }
            OutboundDraft draft = buildPrepDraft(event);
            draftRepository.save(draft);
            created++;
            log.info("Meeting prep draft created for event #{} — {}", event.getId(), event.getTitle());
        }
        return created;
    }

    @Transactional
    public int ensurePostMeetingNoteDrafts() {
        LocalDateTime since = LocalDateTime.now().minusHours(2);
        LocalDateTime until = LocalDateTime.now();
        List<CalendarEvent> recent = calendarRepository.findInRange(since, until, null, null);

        int created = 0;
        for (CalendarEvent event : recent) {
            if (event.getEndAt() != null && event.getEndAt().isAfter(LocalDateTime.now())) continue;
            if (draftRepository.findFirstByCalendarEventIdAndDraftTypeAndStatusIn(
                event.getId(), DraftType.POST_MEETING_NOTE,
                Arrays.asList(DraftStatus.DRAFT, DraftStatus.READY)).isPresent()) {
                continue;
            }
            OutboundDraft draft = buildPostMeetingDraft(event);
            draftRepository.save(draft);
            created++;
        }
        return created;
    }

    private OutboundDraft buildPrepDraft(CalendarEvent event) {
        OutboundDraft draft = new OutboundDraft();
        draft.setDraftType(DraftType.MEETING_PREP);
        draft.setCalendarEventId(event.getId());
        draft.setChannel(DraftChannel.INTERNAL);
        draft.setSubject("Meeting prep: " + event.getTitle());
        draft.setStatus(DraftStatus.READY);
        draft.setBody(buildPrepBody(event));
        draft.setContextBundle(draft.getBody());
        return draft;
    }

    private OutboundDraft buildPostMeetingDraft(CalendarEvent event) {
        OutboundDraft draft = new OutboundDraft();
        draft.setDraftType(DraftType.POST_MEETING_NOTE);
        draft.setCalendarEventId(event.getId());
        draft.setChannel(DraftChannel.INTERNAL);
        draft.setSubject("Post-meeting notes: " + event.getTitle());
        draft.setStatus(DraftStatus.DRAFT);
        draft.setBody(buildPostMeetingTemplate(event));
        return draft;
    }

    private String buildPrepBody(CalendarEvent event) {
        List<String> lines = new ArrayList<>();
        lines.add("📋 Meeting prep — " + event.getTitle());
        lines.add("When: " + event.getStartAt().format(FMT)
            + (event.getLocation() != null ? " @ " + event.getLocation() : ""));
        if (event.getDescription() != null) lines.add("Agenda: " + event.getDescription());

        if (event.getContactId() != null) {
            Contact c = contactRepository.findById(event.getContactId()).orElse(null);
            if (c != null) lines.add("Attendee: " + c.getName() + " (" + c.getRole() + ")");

            for (Note n : noteRepository.findByContactIdOrderByCreatedAtDesc(event.getContactId(), PageRequest.of(0, 3))) {
                lines.add("Note: " + truncate(n.getContent(), 150));
            }

            appendRecentMessages(lines, c);
        }
        lines.add("\nReview this prep, then add meeting notes after the call.");
        return String.join("\n", lines);
    }

    private void appendRecentMessages(List<String> lines, Contact c) {
        int added = 0;
        for (EmailMessageRecord m : emailRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (c.getEmail() != null && c.getEmail().equalsIgnoreCase(m.getSenderEmail())) {
                lines.add("Recent email: " + truncate(m.getSummary() != null ? m.getSummary() : m.getSubject(), 100));
                if (++added >= 2) return;
            }
        }
        for (WhatsAppMessageRecord m : whatsAppRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (c.getPhone() != null && c.getPhone().equals(m.getSenderPhone())) {
                lines.add("Recent WhatsApp: " + truncate(m.getSummary(), 100));
                if (++added >= 2) return;
            }
        }
    }

    private String buildPostMeetingTemplate(CalendarEvent event) {
        return """
            Meeting: %s
            Date: %s
            
            Discussion points:
            - 
            
            Decisions:
            - 
            
            Action items (who / what / when):
            - 
            
            Follow-up date:
            """.formatted(event.getTitle(), event.getStartAt().format(FMT));
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
