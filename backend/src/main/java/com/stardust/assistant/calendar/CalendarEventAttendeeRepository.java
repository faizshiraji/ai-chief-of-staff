package com.stardust.assistant.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CalendarEventAttendeeRepository extends JpaRepository<CalendarEventAttendee, Long> {
    List<CalendarEventAttendee> findByEventIdOrderByIdAsc(Long eventId);
    void deleteByEventId(Long eventId);
}
