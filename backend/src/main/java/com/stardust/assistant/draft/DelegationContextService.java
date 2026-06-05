package com.stardust.assistant.draft;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.MessageSource;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.Task;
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
public class DelegationContextService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final NoteRepository noteRepository;
    private final CalendarEventRepository calendarRepository;
    private final ContactRepository contactRepository;

    public String buildContextBundle(Long messageRecordId, String messageSource, Long contactId) {
        List<String> sections = new ArrayList<>();

        if (messageRecordId != null && messageSource != null) {
            String msg = loadMessageSummary(messageRecordId, messageSource);
            if (!msg.isBlank()) sections.add("Original message:\n" + msg);
        }

        if (contactId != null) {
            Contact contact = contactRepository.findById(contactId).orElse(null);
            if (contact != null) {
                sections.add("Contact: " + contact.getName() + " (P" + contact.getPriority()
                    + ", " + contact.getRole() + ")");
            }

            for (Note n : noteRepository.findByContactIdOrderByCreatedAtDesc(contactId, PageRequest.of(0, 3))) {
                sections.add("Note: " + truncate(n.getTitle() != null ? n.getTitle() : "Note", 60)
                    + " — " + truncate(n.getContent(), 200));
            }

            LocalDateTime from = LocalDate.now().atStartOfDay();
            LocalDateTime to = LocalDate.now().plusDays(7).atTime(LocalTime.MAX);
            for (CalendarEvent e : calendarRepository.findInRange(from, to, null, null)) {
                if (contactId.equals(e.getContactId())) {
                    sections.add("Calendar: " + e.getStartAt().format(FMT) + " — " + e.getTitle()
                        + (e.getLocation() != null ? " @ " + e.getLocation() : ""));
                }
            }
        }

        return String.join("\n\n", sections);
    }

    public String buildDelegationBody(Task task, Contact delegate, String contextBundle) {
        StringBuilder sb = new StringBuilder();
        sb.append("Hi ").append(delegate.getName() != null ? delegate.getName() : "team").append(",\n\n");
        if (task.getDelegateMessage() != null && !task.getDelegateMessage().isBlank()) {
            sb.append(task.getDelegateMessage().trim());
        } else {
            sb.append("Please handle: ").append(task.getTitle());
            if (task.getActionDetail() != null) sb.append("\n").append(task.getActionDetail());
        }
        if (contextBundle != null && !contextBundle.isBlank()) {
            sb.append("\n\n--- Context ---\n").append(contextBundle);
        }
        return sb.toString();
    }

    public String buildReplyBody(String aiDraft, String contextBundle) {
        if (aiDraft != null && !aiDraft.isBlank()) return aiDraft.trim();
        return contextBundle != null ? contextBundle : "";
    }

    private String loadMessageSummary(Long recordId, String source) {
        if ("WHATSAPP".equalsIgnoreCase(source) || "whatsapp".equalsIgnoreCase(source)) {
            return whatsAppRepository.findById(recordId).map(this::formatWa).orElse("");
        }
        return emailRepository.findById(recordId).map(this::formatEmail).orElse("");
    }

    private String formatEmail(EmailMessageRecord m) {
        return "From: " + (m.getSenderName() != null ? m.getSenderName() : m.getSenderEmail())
            + "\nSubject: " + (m.getSubject() != null ? m.getSubject() : "(none)")
            + "\nSummary: " + (m.getSummary() != null ? m.getSummary() : truncate(m.getBodyText(), 300));
    }

    private String formatWa(WhatsAppMessageRecord m) {
        return "From: " + (m.getSenderName() != null ? m.getSenderName() : m.getSenderPhone())
            + "\nSummary: " + (m.getSummary() != null ? m.getSummary() : truncate(m.getBodyText(), 300));
    }

    public MessageSource toNoteSource(String messageSource) {
        return "whatsapp".equalsIgnoreCase(messageSource) || "WHATSAPP".equals(messageSource)
            ? MessageSource.WHATSAPP : MessageSource.EMAIL;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
