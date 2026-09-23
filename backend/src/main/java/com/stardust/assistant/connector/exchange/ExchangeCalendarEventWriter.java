package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventAttendee;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarEventSource;
import com.stardust.assistant.calendar.CalendarEventType;
import com.stardust.assistant.contact.Contact;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExchangeCalendarEventWriter {

    private final CalendarEventRepository calendarEventRepository;

    @Transactional
    public boolean upsert(String mailbox, ExchangeAppointmentDto appointment, Map<String, Contact> contactsByEmail) {
        if (appointment.externalId() == null || appointment.startAt() == null) {
            return false;
        }

        CalendarEvent event = calendarEventRepository
            .findBySourceAndMailboxEmailAndExternalId(
                CalendarEventSource.EXCHANGE, mailbox, appointment.externalId())
            .orElseGet(() -> {
                CalendarEvent created = new CalendarEvent();
                created.setSource(CalendarEventSource.EXCHANGE);
                created.setMailboxEmail(mailbox);
                created.setExternalId(appointment.externalId());
                return created;
            });

        event.setTitle(appointment.title());
        event.setDescription(appointment.description());
        event.setLocation(trimToNull(appointment.location()));
        event.setStartAt(appointment.startAt());
        event.setEndAt(appointment.endAt());
        event.setAllDay(appointment.allDay());
        event.setEventType(CalendarEventType.MEETING);
        applyAttendees(event, appointment.attendeeEmails(), contactsByEmail);

        calendarEventRepository.save(event);
        return true;
    }

    private void applyAttendees(
        CalendarEvent event,
        List<String> attendeeEmails,
        Map<String, Contact> contactsByEmail
    ) {
        event.getAttendees().clear();
        Set<Long> seen = new LinkedHashSet<>();
        Long primaryContactId = null;

        for (String email : attendeeEmails) {
            if (email == null || email.isBlank()) continue;
            Contact contact = contactsByEmail.get(email.trim().toLowerCase(Locale.ROOT));
            if (contact == null || !seen.add(contact.getId())) continue;

            CalendarEventAttendee attendee = new CalendarEventAttendee();
            attendee.setEvent(event);
            attendee.setContactId(contact.getId());
            attendee.setPriority(contact.getPriority());
            event.getAttendees().add(attendee);

            if (primaryContactId == null) {
                primaryContactId = contact.getId();
            }
        }

        event.setContactId(primaryContactId);
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
