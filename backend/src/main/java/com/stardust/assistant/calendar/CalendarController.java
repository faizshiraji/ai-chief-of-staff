package com.stardust.assistant.calendar;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
@Tag(name = "Calendar", description = "Manual calendar events for meetings, reminders, and tasks")
public class CalendarController {

    private final CalendarEventRepository calendarEventRepository;

    @GetMapping
    @Operation(summary = "List calendar events in a date range")
    public List<CalendarEvent> list(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) CalendarEventType type,
        @RequestParam(required = false) String q
    ) {
        LocalDate startDate = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate endDate = to != null ? to : startDate.plusMonths(1).minusDays(1);
        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "to must be on or after from");
        }

        LocalDateTime rangeStart = startDate.atStartOfDay();
        LocalDateTime rangeEnd = endDate.atTime(LocalTime.MAX);
        String query = (q == null || q.isBlank()) ? null : q.trim();
        return calendarEventRepository.findInRange(rangeStart, rangeEnd, type, query);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get calendar event by id")
    public CalendarEvent get(@PathVariable Long id) {
        return calendarEventRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Calendar event not found"));
    }

    @PostMapping
    @Operation(summary = "Create calendar event")
    public CalendarEvent create(@RequestBody CalendarEventRequest request) {
        validate(request);
        CalendarEvent event = new CalendarEvent();
        map(event, request);
        return calendarEventRepository.save(event);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update calendar event")
    public CalendarEvent update(@PathVariable Long id, @RequestBody CalendarEventRequest request) {
        validate(request);
        CalendarEvent event = calendarEventRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Calendar event not found"));
        map(event, request);
        return calendarEventRepository.save(event);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete calendar event")
    public void delete(@PathVariable Long id) {
        if (!calendarEventRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Calendar event not found");
        }
        calendarEventRepository.deleteById(id);
    }

    private void validate(CalendarEventRequest request) {
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required");
        }
        if (request.getStartAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAt is required");
        }
        if (request.getEndAt() != null && request.getEndAt().isBefore(request.getStartAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endAt must be on or after startAt");
        }
    }

    private void map(CalendarEvent event, CalendarEventRequest request) {
        event.setTitle(request.getTitle().trim());
        event.setDescription(trimOrNull(request.getDescription()));
        event.setLocation(trimOrNull(request.getLocation()));
        event.setStartAt(request.getStartAt());
        event.setEndAt(request.getEndAt());
        event.setAllDay(request.getAllDay() != null && request.getAllDay());
        event.setEventType(request.getEventType() != null ? request.getEventType() : CalendarEventType.MEETING);
        event.setContactId(request.getContactId());
        event.setReminderMinutes(request.getReminderMinutes());
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
