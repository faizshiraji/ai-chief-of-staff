package com.stardust.assistant.task;

import org.springframework.data.domain.Page;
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
    Optional<Task> findByJiraIssueKey(String jiraIssueKey);

    List<Task> findBySourceSenderNameIgnoreCaseAndStatusInOrderByCreatedAtDesc(
        String sourceSenderName, List<String> statuses, Pageable pageable);

    List<Task> findBySourceContactIdAndStatusInOrderByCreatedAtDesc(
        Long sourceContactId, List<String> statuses, Pageable pageable);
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

    @Query("""
        select t from Task t
        where (:status is null or t.status = :status)
          and (:urgency is null or t.urgency = :urgency)
          and (:messageSource is null or t.messageSource = :messageSource)
          and (
            :q is null or :q = ''
            or lower(t.title) like lower(concat('%', :q, '%'))
            or lower(t.actionDetail) like lower(concat('%', :q, '%'))
            or lower(t.summary) like lower(concat('%', :q, '%'))
            or lower(t.summaryBn) like lower(concat('%', :q, '%'))
            or lower(t.actionDetailBn) like lower(concat('%', :q, '%'))
            or lower(t.sourceSenderName) like lower(concat('%', :q, '%'))
            or lower(t.sourceSenderIdentifier) like lower(concat('%', :q, '%'))
            or lower(t.suggestedAction) like lower(concat('%', :q, '%'))
          )
        """)
    Page<Task> searchFiltered(
        @Param("status") String status,
        @Param("urgency") String urgency,
        @Param("messageSource") String messageSource,
        @Param("q") String q,
        Pageable pageable
    );

    long countByStatus(String status);

    @Query("""
        select t from Task t
        where t.status not in ('DISMISSED', 'COMPLETED')
          and (
            lower(t.title) like '%"type":"error"%'
            or lower(t.title) like '%rate_limit_error%'
            or lower(t.title) like '%authentication_error%'
            or lower(t.summary) like '%"type":"error"%'
            or lower(t.summary) like '%rate_limit_error%'
            or lower(t.actionDetail) like '%rate_limit_error%'
            or lower(t.title) like '%requests per minute%'
            or lower(t.summary) like '%requests per minute%'
          )
        order by t.id asc
        """)
    List<Task> findJunkApiErrorTasks();

    @Query("""
        select t from Task t
        where lower(t.summary) like '%rate_limit_error%'
           or lower(t.summary) like '%"type":"error"%'
           or lower(t.summaryBn) like '%rate_limit_error%'
           or lower(t.actionDetail) like '%rate_limit_error%'
           or lower(t.actionDetailBn) like '%rate_limit_error%'
           or lower(t.title) like '%rate_limit_error%'
           or lower(t.title) like '%"type":"error"%'
        order by t.id asc
        """)
    List<Task> findTasksWithJunkSummaries();

    @Query("select t.status, count(t) from Task t group by t.status")
    List<Object[]> countGroupByStatus();
}
