package com.stardust.assistant.connector.jira;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JiraIssueRepository extends JpaRepository<JiraIssue, Long> {

    Optional<JiraIssue> findByIssueKey(String issueKey);

    List<JiraIssue> findByStatusCategoryNotIgnoreCaseOrderByJiraUpdatedAtDesc(String statusCategory);

    @Query("""
        select j from JiraIssue j
        where lower(j.statusCategory) <> 'done'
          and j.assigneeEmail is not null
          and lower(j.assigneeEmail) = lower(:email)
        order by j.jiraUpdatedAt desc
        """)
    List<JiraIssue> findOpenByAssigneeEmail(@Param("email") String email);

    @Query("""
        select j from JiraIssue j
        where lower(j.statusCategory) <> 'done'
          and j.assigneeContactId is not null
        order by j.jiraUpdatedAt asc
        """)
    List<JiraIssue> findOpenWithAssigneeContact();

    @Query("""
        select j from JiraIssue j
        where (:projectKey is null or j.projectKey = :projectKey)
          and (:status is null or j.status = :status)
          and (
            :assignee is null
            or (
              :assignee = '__unassigned__'
              and (j.assigneeEmail is null or j.assigneeEmail = '')
              and (j.assigneeDisplayName is null or j.assigneeDisplayName = '')
            )
            or lower(j.assigneeEmail) = lower(:assignee)
            or lower(j.assigneeDisplayName) = lower(:assignee)
          )
          and (:excludeDone = false or lower(coalesce(j.statusCategory, '')) <> 'done')
          and (
            :q is null or :q = ''
            or lower(j.issueKey) like lower(concat('%', :q, '%'))
            or lower(j.summary) like lower(concat('%', :q, '%'))
            or lower(j.assigneeDisplayName) like lower(concat('%', :q, '%'))
            or lower(j.status) like lower(concat('%', :q, '%'))
          )
          and (
            :dateField is null
            or (
              :dateField = 'updated'
              and (:fromAt is null or j.jiraUpdatedAt >= :fromAt)
              and (:toAt is null or j.jiraUpdatedAt <= :toAt)
            )
            or (
              :dateField = 'created'
              and (:fromAt is null or j.jiraCreatedAt >= :fromAt)
              and (:toAt is null or j.jiraCreatedAt <= :toAt)
            )
            or (
              :dateField = 'due'
              and (:fromDate is null or j.dueDate >= :fromDate)
              and (:toDate is null or j.dueDate <= :toDate)
            )
          )
        """)
    Page<JiraIssue> searchFiltered(
        @Param("projectKey") String projectKey,
        @Param("status") String status,
        @Param("assignee") String assignee,
        @Param("excludeDone") boolean excludeDone,
        @Param("q") String q,
        @Param("dateField") String dateField,
        @Param("fromAt") LocalDateTime fromAt,
        @Param("toAt") LocalDateTime toAt,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
        Pageable pageable
    );

    @Query("""
        select j.status, count(j) from JiraIssue j
        where (:excludeDone = false or lower(coalesce(j.statusCategory, '')) <> 'done')
        group by j.status
        order by count(j) desc
        """)
    List<Object[]> countByStatus(@Param("excludeDone") boolean excludeDone);

    @Query("""
        select j.projectKey, count(j) from JiraIssue j
        where (:excludeDone = false or lower(coalesce(j.statusCategory, '')) <> 'done')
        group by j.projectKey
        order by j.projectKey
        """)
    List<Object[]> countByProject(@Param("excludeDone") boolean excludeDone);

    @Query("""
        select coalesce(j.assigneeDisplayName, '(Unassigned)'),
               coalesce(j.assigneeEmail, ''),
               count(j)
        from JiraIssue j
        where (:excludeDone = false or lower(coalesce(j.statusCategory, '')) <> 'done')
        group by j.assigneeDisplayName, j.assigneeEmail
        order by count(j) desc, j.assigneeDisplayName
        """)
    List<Object[]> countByAssignee(@Param("excludeDone") boolean excludeDone);

    @Query("""
        select coalesce(j.assigneeDisplayName, '(Unassigned)'), count(j)
        from JiraIssue j
        where lower(coalesce(j.statusCategory, '')) <> 'done'
          and (:projectKey is null or j.projectKey = :projectKey)
        group by j.assigneeDisplayName
        order by count(j) desc
        """)
    List<Object[]> countOpenByAssignee(@Param("projectKey") String projectKey);

    @Query("""
        select j from JiraIssue j
        where lower(coalesce(j.statusCategory, '')) <> 'done'
          and (:projectKey is null or j.projectKey = :projectKey)
        """)
    List<JiraIssue> findOpenIssues(@Param("projectKey") String projectKey);

    @Query("""
        select distinct j.status from JiraIssue j
        where j.status is not null and j.status <> ''
        order by j.status
        """)
    List<String> findDistinctStatuses();

    @Query("""
        select distinct j.projectKey from JiraIssue j
        where j.projectKey is not null and j.projectKey <> ''
        order by j.projectKey
        """)
    List<String> findDistinctProjects();

    @Query("""
        select j from JiraIssue j
        where (
            :assignee = '__unassigned__'
            and (j.assigneeEmail is null or j.assigneeEmail = '')
            and (j.assigneeDisplayName is null or j.assigneeDisplayName = '')
          )
          or lower(j.assigneeEmail) = lower(:assignee)
          or lower(j.assigneeDisplayName) = lower(:assignee)
        """)
    List<JiraIssue> findByAssignee(@Param("assignee") String assignee);
}
