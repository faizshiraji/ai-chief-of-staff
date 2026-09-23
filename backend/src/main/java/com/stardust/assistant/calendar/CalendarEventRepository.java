package com.stardust.assistant.calendar;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

    Optional<CalendarEvent> findBySourceAndMailboxEmailAndExternalId(
        CalendarEventSource source, String mailboxEmail, String externalId);

    @Query("""
        select e from CalendarEvent e
        where e.startAt <= :to
          and (e.endAt is null or e.endAt >= :from)
          and (:eventType is null or e.eventType = :eventType)
          and (:q is null or e.title like concat('%', :q, '%')
               or e.description like concat('%', :q, '%')
               or e.location like concat('%', :q, '%'))
        order by e.startAt asc
        """)
    List<CalendarEvent> findInRange(
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to,
        @Param("eventType") CalendarEventType eventType,
        @Param("q") String q
    );
}
