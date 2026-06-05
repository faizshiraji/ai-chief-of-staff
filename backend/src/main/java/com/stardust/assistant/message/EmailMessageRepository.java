package com.stardust.assistant.message;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface EmailMessageRepository extends JpaRepository<EmailMessageRecord, Long> {
    boolean existsByExternalId(String externalId);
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
}
