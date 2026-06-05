package com.stardust.assistant.task;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByStatusOrderByCreatedAtDesc(String status);
    List<Task> findAllByOrderByCreatedAtDesc();
    Optional<Task> findByMessageRecordIdAndMessageSource(Long messageRecordId, String messageSource);
    Optional<Task> findByCalendarEventId(Long calendarEventId);
    List<Task> findByReminderAtBeforeAndReminderSentFalseAndStatusIn(
        LocalDateTime before, List<String> statuses);
    List<Task> findByStatusInOrderByCreatedAtDesc(List<String> statuses);
    long countByStatusIn(List<String> statuses);

    @Query("""
        select t from Task t
        where lower(t.title) like lower(concat('%', :q, '%'))
           or lower(t.actionDetail) like lower(concat('%', :q, '%'))
        order by t.createdAt desc
        """)
    List<Task> search(@Param("q") String q, Pageable pageable);
}
