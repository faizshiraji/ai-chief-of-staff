package com.stardust.assistant.calendar;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CalendarService {

    private final ContactRepository contactRepository;

    public void enrichAttendees(List<CalendarEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        Set<Long> contactIds = new HashSet<>();
        for (CalendarEvent event : events) {
            if (event.getAttendees() != null) {
                for (CalendarEventAttendee attendee : event.getAttendees()) {
                    if (attendee.getContactId() != null) {
                        contactIds.add(attendee.getContactId());
                    }
                }
            }
            if (event.getContactId() != null) {
                contactIds.add(event.getContactId());
            }
        }
        Map<Long, Contact> contacts = contactRepository.findAllById(contactIds).stream()
            .collect(Collectors.toMap(Contact::getId, Function.identity()));

        for (CalendarEvent event : events) {
            ensureAttendeesFromLegacyContact(event, contacts);
            populateAttendeeDetails(event.getAttendees(), contacts);
        }
    }

    public void applyAttendees(CalendarEvent event, CalendarEventRequest request) {
        List<CalendarAttendeeRequest> requested = request.getAttendees() != null
            ? request.getAttendees()
            : List.of();

        if (requested.isEmpty() && request.getContactId() != null) {
            CalendarAttendeeRequest legacy = new CalendarAttendeeRequest();
            legacy.setContactId(request.getContactId());
            requested = List.of(legacy);
        }

        Map<Long, Contact> contacts = contactRepository.findAllById(
            requested.stream()
                .map(CalendarAttendeeRequest::getContactId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Contact::getId, Function.identity()));

        event.getAttendees().clear();
        LinkedHashSet<Long> seen = new LinkedHashSet<>();
        for (CalendarAttendeeRequest attendeeRequest : requested) {
            if (attendeeRequest.getContactId() == null || !seen.add(attendeeRequest.getContactId())) {
                continue;
            }
            Contact contact = contacts.get(attendeeRequest.getContactId());
            if (contact == null) {
                continue;
            }
            CalendarEventAttendee attendee = new CalendarEventAttendee();
            attendee.setEvent(event);
            attendee.setContactId(contact.getId());
            attendee.setPriority(resolvePriority(attendeeRequest.getPriority(), contact.getPriority()));
            event.getAttendees().add(attendee);
        }

        event.setContactId(event.getAttendees().isEmpty() ? null : event.getAttendees().get(0).getContactId());
    }

    private static void ensureAttendeesFromLegacyContact(CalendarEvent event, Map<Long, Contact> contacts) {
        if ((event.getAttendees() == null || event.getAttendees().isEmpty()) && event.getContactId() != null) {
            CalendarEventAttendee attendee = new CalendarEventAttendee();
            attendee.setEvent(event);
            attendee.setContactId(event.getContactId());
            Contact contact = contacts.get(event.getContactId());
            attendee.setPriority(contact != null ? contact.getPriority() : 3);
            event.setAttendees(new ArrayList<>(List.of(attendee)));
        }
    }

    private static void populateAttendeeDetails(List<CalendarEventAttendee> attendees, Map<Long, Contact> contacts) {
        if (attendees == null) {
            return;
        }
        for (CalendarEventAttendee attendee : attendees) {
            Contact contact = contacts.get(attendee.getContactId());
            if (contact == null) {
                continue;
            }
            attendee.setContactName(contact.getName());
            attendee.setContactRole(contact.getRole());
            if (attendee.getPriority() == null) {
                attendee.setPriority(contact.getPriority());
            }
        }
    }

    private static int resolvePriority(Integer requested, int contactPriority) {
        if (requested != null && requested >= 1 && requested <= 4) {
            return requested;
        }
        return contactPriority >= 1 && contactPriority <= 4 ? contactPriority : 3;
    }
}
