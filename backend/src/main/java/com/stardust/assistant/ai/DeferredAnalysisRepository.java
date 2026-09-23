package com.stardust.assistant.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeferredAnalysisRepository extends JpaRepository<DeferredAnalysis, Long> {
    List<DeferredAnalysis> findByStatusOrderByCreatedAtAsc(String status);

    Optional<DeferredAnalysis> findByMessageRecordIdAndMessageSource(
        Long messageRecordId, String messageSource);
}
