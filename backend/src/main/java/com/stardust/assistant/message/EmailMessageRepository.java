package com.stardust.assistant.message;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailMessageRepository extends JpaRepository<EmailMessageRecord, Long> {

    long countByExternalIdStartingWith(String prefix);

    List<EmailMessageRecord> findByExternalIdStartingWithOrderByIdAsc(String prefix, Pageable pageable);
    boolean existsByExternalId(String externalId);

    Optional<EmailMessageRecord> findByExternalId(String externalId);
    List<EmailMessageRecord> findTop100ByOrderByIngestedAtDesc();
    List<EmailMessageRecord> findTop500ByOrderByIngestedAtDesc();

    @Query("""
        select m from EmailMessageRecord m
        where lower(m.subject) like lower(concat('%', :q, '%'))
           or lower(m.summary) like lower(concat('%', :q, '%'))
           or lower(m.senderName) like lower(concat('%', :q, '%'))
           or lower(m.senderEmail) like lower(concat('%', :q, '%'))
           or lower(m.bodyText) like lower(concat('%', :q, '%'))
        order by m.ingestedAt desc
        """)
    List<EmailMessageRecord> search(@Param("q") String q, Pageable pageable);

    @Query("""
        select coalesce(sum(m.estimatedCostUsd), 0) from EmailMessageRecord m
        where m.analyzedAt >= :start and m.analyzedAt <= :end
        """)
    BigDecimal sumCostBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("""
        select count(m) from EmailMessageRecord m
        where m.analyzedAt >= :start and m.analyzedAt <= :end
          and m.analysisStatus is not null
          and m.analysisStatus not in ('PENDING', 'PENDING_DEFERRED')
        """)
    long countAnalyzedBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select min(m.receivedAt) from EmailMessageRecord m")
    Optional<LocalDateTime> findOldestReceivedAt();

    @Query("select max(m.ingestedAt) from EmailMessageRecord m")
    Optional<LocalDateTime> findLatestIngestedAt();

    List<EmailMessageRecord> findByIngestedAtGreaterThanEqualOrderByIngestedAtAsc(
        LocalDateTime since, Pageable pageable);

    List<EmailMessageRecord> findByIngestedAtGreaterThanEqualOrderByIngestedAtDesc(
        LocalDateTime since, Pageable pageable);

    List<EmailMessageRecord> findByIngestedAtLessThanOrderByIngestedAtAsc(
        LocalDateTime cutoff, Pageable pageable);

    @Query("""
        select m.estimatedCostUsd from EmailMessageRecord m
        where m.analysisStatus = 'ANALYZED' and m.estimatedCostUsd is not null
        order by m.analyzedAt desc
        """)
    List<BigDecimal> findRecentAnalyzedCosts(Pageable pageable);

    @Query(value = """
        select date(analyzed_at) as d, coalesce(routed_to, 'UNKNOWN') as r, count(*) as n
        from email_messages
        where analyzed_at >= :start
        group by date(analyzed_at), coalesce(routed_to, 'UNKNOWN')
        """, nativeQuery = true)
    List<Object[]> countRoutedByDaySince(@Param("start") LocalDateTime start);

    @Query(value = """
        select date(analyzed_at) as d, coalesce(sum(estimated_cost_usd), 0) as c
        from email_messages
        where analyzed_at >= :start
          and (routed_to is null or routed_to in ('HAIKU', 'SONNET', 'FALLBACK'))
        group by date(analyzed_at)
        """, nativeQuery = true)
    List<Object[]> sumLlmCostByDaySince(@Param("start") LocalDateTime start);

    @Query(value = """
        select date(analyzed_at) as d,
               count(*) as compared,
               sum(case when upper(ml_urgency) = upper(urgency) then 1 else 0 end) as urg_ok,
               sum(case when upper(ml_action) = upper(suggested_action) then 1 else 0 end) as act_ok
        from email_messages
        where analyzed_at >= :start
          and ml_urgency is not null
          and urgency is not null
          and routed_to in ('HAIKU', 'SONNET', 'FALLBACK')
        group by date(analyzed_at)
        """, nativeQuery = true)
    List<Object[]> shadowAgreementByDaySince(@Param("start") LocalDateTime start);

    @Modifying
    @Query("""
        update EmailMessageRecord m set m.summary = null, m.actionDetail = null
        where lower(m.summary) like '%rate_limit_error%'
           or lower(m.summary) like '%"type":"error"%'
           or lower(m.actionDetail) like '%rate_limit_error%'
        """)
    int clearJunkSummaries();
}
