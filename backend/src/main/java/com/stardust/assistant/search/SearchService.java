package com.stardust.assistant.search;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SearchService {

    private final NoteRepository noteRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final TaskRepository taskRepository;
    private final ContactRepository contactRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final WhatsAppMessageRepository whatsAppMessageRepository;

    public SearchResponseDto search(String query, int limit) {
        if (query == null || query.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Query is required");
        }
        String q = query.trim();
        int perType = Math.max(3, Math.min(limit / 5, 20));
        int safeLimit = Math.max(5, Math.min(limit, 100));

        List<SearchHitDto> hits = new ArrayList<>();

        for (Note n : noteRepository.search(null, null, null, q, PageRequest.of(0, perType))) {
            hits.add(hit("NOTE", n.getId(), titleOrDefault(n.getTitle(), "Note"),
                truncate(n.getContent(), 120), "/notes", toLocal(n.getCreatedAt())));
        }

        LocalDateTime from = LocalDate.now().minusYears(1).atStartOfDay();
        LocalDateTime to = LocalDate.now().plusYears(1).atTime(LocalTime.MAX);
        for (CalendarEvent e : calendarEventRepository.findInRange(from, to, null, q)) {
            if (hits.stream().filter(h -> "CALENDAR".equals(h.getType())).count() >= perType) break;
            hits.add(hit("CALENDAR", e.getId(), e.getTitle(),
                truncate(e.getDescription(), 120), "/calendar", e.getStartAt()));
        }

        for (Task t : taskRepository.search(q, PageRequest.of(0, perType))) {
            hits.add(hit("TASK", t.getId(), t.getTitle(),
                truncate(t.getActionDetail(), 120), "/tasks", t.getCreatedAt()));
        }

        for (Contact c : contactRepository.search(q, PageRequest.of(0, perType))) {
            hits.add(hit("CONTACT", c.getId(), c.getName(),
                contactSnippet(c), "/contacts", null));
        }

        for (EmailMessageRecord m : emailMessageRepository.search(q, PageRequest.of(0, perType))) {
            hits.add(hit("MESSAGE_EMAIL", m.getId(),
                m.getSubject() != null ? m.getSubject() : "Email",
                truncate(m.getSummary(), 120), "/inbox", m.getIngestedAt()));
        }

        for (WhatsAppMessageRecord m : whatsAppMessageRepository.search(q, PageRequest.of(0, perType))) {
            hits.add(hit("MESSAGE_WHATSAPP", m.getId(), "WhatsApp",
                truncate(m.getSummary(), 120), "/inbox", m.getIngestedAt()));
        }

        hits.sort(Comparator.comparing(SearchHitDto::getTimestamp,
            Comparator.nullsLast(Comparator.reverseOrder())));

        if (hits.size() > safeLimit) {
            hits = hits.subList(0, safeLimit);
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (SearchHitDto h : hits) {
            counts.merge(h.getType(), 1, Integer::sum);
        }

        SearchResponseDto response = new SearchResponseDto();
        response.setQuery(q);
        response.setResults(hits);
        response.setCountsByType(counts);
        return response;
    }

    private static SearchHitDto hit(String type, Long id, String title, String snippet, String route,
                                    LocalDateTime timestamp) {
        SearchHitDto hit = new SearchHitDto();
        hit.setType(type);
        hit.setId(id);
        hit.setTitle(title);
        hit.setSnippet(snippet);
        hit.setRoute(route);
        hit.setTimestamp(timestamp);
        return hit;
    }

    private static String contactSnippet(Contact c) {
        StringBuilder sb = new StringBuilder();
        if (c.getRole() != null) sb.append(c.getRole());
        if (c.getEmail() != null) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(c.getEmail());
        }
        return sb.toString();
    }

    private static LocalDateTime toLocal(java.time.Instant instant) {
        return instant != null ? LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault()) : null;
    }

    private static String titleOrDefault(String title, String fallback) {
        return title != null && !title.isBlank() ? title : fallback;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
