package com.stardust.assistant.capture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.ai.ClaudeResponseParser;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarEventType;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.memory.ContactMemoryService;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static com.stardust.assistant.capture.QuickCaptureDtos.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuickCaptureService {

    private final ClaudeSettingsService claudeSettingsService;
    private final ContactRepository contactRepository;
    private final NoteRepository noteRepository;
    private final TaskRepository taskRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final ContactMemoryService contactMemoryService;
    private final AppCacheService cache;
    private final ObjectMapper objectMapper;
    private final OkHttpClient httpClient = new OkHttpClient();

    public ParseResponse parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Text is required");
        }
        String input = text.trim();
        ParseResponse response = new ParseResponse();
        response.setInput(input);

        ClaudeRuntimeConfig cfg = claudeSettingsService.getRuntimeConfig();
        if (!cfg.isConfigured() || !cfg.isEnabled()) {
            response.setParseStatus("FALLBACK");
            response.setMessage("Claude not configured — using rule-based parse");
            applyFallbackParse(response, input);
            return response;
        }

        try {
            String contactNames = contactRepository.findByActiveTrue().stream()
                .map(Contact::getName)
                .filter(n -> n != null && !n.isBlank())
                .limit(80)
                .reduce((a, b) -> a + ", " + b)
                .orElse("none");

            String today = LocalDate.now().toString();
            String prompt = """
                Parse this quick capture into structured items for a personal chief-of-staff assistant.
                Today is %s. Timezone: Asia/Dhaka.

                Known contacts: %s

                User input: "%s"

                Return ONLY valid JSON (no markdown) with this shape:
                {
                  "contact_name": "matched contact or null",
                  "note": { "title": "short title or null", "content": "note body or null" },
                  "task": {
                    "title": "task title or null",
                    "action_detail": "details or null",
                    "urgency": "HIGH|MEDIUM|LOW",
                    "reminder_at": "ISO-8601 local datetime or null",
                    "reminder_label": "label or null"
                  },
                  "calendar": {
                    "title": "event title or null",
                    "description": "details or null",
                    "location": "location or null",
                    "start_at": "ISO-8601 local datetime or null",
                    "end_at": "ISO-8601 local datetime or null",
                    "all_day": false,
                    "event_type": "MEETING|REMINDER|TASK|PERSONAL|OTHER"
                  }
                }

                Rules:
                - Omit sections not implied by the input (use null fields).
                - "Follow up Friday" should set task.reminder_at to next Friday 09:00.
                - Meetings imply calendar; follow-ups imply task; context implies note.
                """.formatted(today, contactNames, input.replace("\"", "\\\""));

            String requestBody = objectMapper.writeValueAsString(
                objectMapper.createObjectNode()
                    .put("model", cfg.getHaikuModel())
                    .put("max_tokens", 1024)
                    .set("messages", objectMapper.createArrayNode()
                        .add(objectMapper.createObjectNode()
                            .put("role", "user")
                            .put("content", prompt)))
            );

            Request request = new Request.Builder()
                .url(cfg.getApiUrl())
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody, MediaType.get("application/json")))
                .build();

            try (Response httpResponse = httpClient.newCall(request).execute()) {
                String body = httpResponse.body() != null ? httpResponse.body().string() : "";
                if (!httpResponse.isSuccessful()) {
                    log.warn("Quick capture Claude error HTTP {}", httpResponse.code());
                    response.setParseStatus("FALLBACK");
                    response.setMessage("AI parse failed — using rule-based parse");
                    applyFallbackParse(response, input);
                    return response;
                }

                String assistantText = ClaudeResponseParser.extractAssistantText(objectMapper.readTree(body));
                JsonNode data = ClaudeResponseParser.parseAnalysisJson(objectMapper, assistantText);
                mapParsed(response, data);
                response.setParseStatus("PARSED");
                response.setMessage("Parsed with Claude");
            }
        } catch (Exception e) {
            log.warn("Quick capture parse failed: {}", e.getMessage());
            response.setParseStatus("FALLBACK");
            response.setMessage("Parse error — using rule-based fallback");
            applyFallbackParse(response, input);
        }

        return response;
    }

    @Transactional
    public ApplyResponse apply(ApplyRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        ApplyResponse result = new ApplyResponse();

        if (request.isCreateNote() && request.getNote() != null
            && request.getNote().getContent() != null && !request.getNote().getContent().isBlank()) {
            Note note = new Note();
            note.setTitle(blankToNull(request.getNote().getTitle()));
            note.setContent(request.getNote().getContent().trim());
            note.setContactId(request.getNote().getContactId());
            Note saved = noteRepository.save(note);
            result.setNoteId(saved.getId());
            result.getCreated().add("NOTE");
            refreshContactMemory(saved.getContactId());
        }

        if (request.isCreateTask() && request.getTask() != null
            && request.getTask().getTitle() != null && !request.getTask().getTitle().isBlank()) {
            Task task = new Task();
            task.setTitle(request.getTask().getTitle().trim());
            task.setActionDetail(request.getTask().getActionDetail());
            task.setUrgency(normalizeUrgency(request.getTask().getUrgency()));
            task.setStatus("PENDING");
            task.setDelegateContactId(request.getTask().getContactId());
            task.setReminderAt(request.getTask().getReminderAt());
            task.setReminderLabel(request.getTask().getReminderLabel());
            task.setCreatedAt(LocalDateTime.now());
            Task saved = taskRepository.save(task);
            result.setTaskId(saved.getId());
            result.getCreated().add("TASK");
        }

        if (request.isCreateCalendar() && request.getCalendar() != null
            && request.getCalendar().getTitle() != null && !request.getCalendar().getTitle().isBlank()
            && request.getCalendar().getStartAt() != null) {
            CalendarEvent event = new CalendarEvent();
            event.setTitle(request.getCalendar().getTitle().trim());
            event.setDescription(request.getCalendar().getDescription());
            event.setLocation(request.getCalendar().getLocation());
            event.setStartAt(request.getCalendar().getStartAt());
            event.setEndAt(request.getCalendar().getEndAt());
            event.setAllDay(Boolean.TRUE.equals(request.getCalendar().getAllDay()));
            event.setEventType(request.getCalendar().getEventType() != null
                ? request.getCalendar().getEventType() : CalendarEventType.MEETING);
            event.setContactId(request.getCalendar().getContactId());
            CalendarEvent saved = calendarEventRepository.save(event);
            result.setCalendarEventId(saved.getId());
            result.getCreated().add("CALENDAR");
        }

        if (result.getCreated().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nothing to create — enable at least one item");
        }
        return result;
    }

    private void mapParsed(ParseResponse response, JsonNode data) {
        String contactName = textOrNull(data.path("contact_name"));
        Contact matched = matchContact(contactName, response.getInput());
        if (matched != null) {
            response.setMatchedContactId(matched.getId());
            response.setMatchedContactName(matched.getName());
        }

        JsonNode noteNode = data.path("note");
        if (!noteNode.isMissingNode() && hasText(noteNode.path("content"))) {
            ProposedNote note = new ProposedNote();
            note.setTitle(textOrNull(noteNode.path("title")));
            note.setContent(noteNode.path("content").asText().trim());
            if (matched != null) {
                note.setContactId(matched.getId());
                note.setContactName(matched.getName());
            }
            response.setNote(note);
        }

        JsonNode taskNode = data.path("task");
        if (!taskNode.isMissingNode() && hasText(taskNode.path("title"))) {
            ProposedTask task = new ProposedTask();
            task.setTitle(taskNode.path("title").asText().trim());
            task.setActionDetail(textOrNull(taskNode.path("action_detail")));
            task.setUrgency(normalizeUrgency(textOrNull(taskNode.path("urgency"))));
            task.setReminderAt(parseDateTime(textOrNull(taskNode.path("reminder_at"))));
            task.setReminderLabel(textOrNull(taskNode.path("reminder_label")));
            if (matched != null) task.setContactId(matched.getId());
            response.setTask(task);
        }

        JsonNode calNode = data.path("calendar");
        if (!calNode.isMissingNode() && hasText(calNode.path("title"))) {
            ProposedCalendar calendar = new ProposedCalendar();
            calendar.setTitle(calNode.path("title").asText().trim());
            calendar.setDescription(textOrNull(calNode.path("description")));
            calendar.setLocation(textOrNull(calNode.path("location")));
            calendar.setStartAt(parseDateTime(textOrNull(calNode.path("start_at"))));
            calendar.setEndAt(parseDateTime(textOrNull(calNode.path("end_at"))));
            calendar.setAllDay(calNode.path("all_day").asBoolean(false));
            calendar.setEventType(parseEventType(textOrNull(calNode.path("event_type"))));
            if (matched != null) calendar.setContactId(matched.getId());
            response.setCalendar(calendar);
        }
    }

    private void applyFallbackParse(ParseResponse response, String input) {
        Contact matched = matchContact(null, input);
        if (matched != null) {
            response.setMatchedContactId(matched.getId());
            response.setMatchedContactName(matched.getName());
        }

        ProposedNote note = new ProposedNote();
        note.setTitle(truncate(input, 60));
        note.setContent(input);
        if (matched != null) {
            note.setContactId(matched.getId());
            note.setContactName(matched.getName());
        }
        response.setNote(note);

        if (input.toLowerCase(Locale.ROOT).contains("follow")) {
            ProposedTask task = new ProposedTask();
            task.setTitle(truncate(input, 80));
            task.setActionDetail(input);
            task.setUrgency("MEDIUM");
            task.setReminderLabel("Follow up");
            task.setReminderAt(LocalDate.now().plusDays(2).atTime(9, 0));
            if (matched != null) task.setContactId(matched.getId());
            response.setTask(task);
        }
    }

    private Contact matchContact(String explicitName, String text) {
        if (explicitName != null && !explicitName.isBlank()) {
            Optional<Contact> exact = contactRepository.findByActiveTrue().stream()
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(explicitName.trim()))
                .findFirst();
            if (exact.isPresent()) return exact.get();
        }
        String haystack = text.toLowerCase(Locale.ROOT);
        return contactRepository.findByActiveTrue().stream()
            .filter(c -> c.getName() != null && haystack.contains(c.getName().toLowerCase(Locale.ROOT)))
            .min((a, b) -> Integer.compare(b.getName().length(), a.getName().length()))
            .orElse(null);
    }

    private void refreshContactMemory(Long contactId) {
        if (contactId == null) return;
        cache.evict("memory:brief:" + contactId);
        cache.evictPrefix("context:dynamic:" + contactId);
        contactMemoryService.refreshBrief(contactId);
    }

    private static String normalizeUrgency(String urgency) {
        if (urgency == null || urgency.isBlank()) return "MEDIUM";
        String u = urgency.toUpperCase(Locale.ROOT);
        return switch (u) {
            case "HIGH", "LOW" -> u;
            default -> "MEDIUM";
        };
    }

    private static CalendarEventType parseEventType(String raw) {
        if (raw == null) return CalendarEventType.MEETING;
        try {
            return CalendarEventType.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return CalendarEventType.MEETING;
        }
    }

    private static LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDateTime.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) {
            try {
                return LocalDate.parse(raw).atTime(9, 0);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private static String textOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String text = node.asText();
        return text != null && !text.isBlank() ? text.trim() : null;
    }

    private static boolean hasText(JsonNode node) {
        return textOrNull(node) != null;
    }

    private static String blankToNull(String s) {
        return s != null && !s.isBlank() ? s.trim() : null;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
