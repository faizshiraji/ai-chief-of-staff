package com.stardust.assistant.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeferredAnalysisRepository extends JpaRepository<DeferredAnalysis, Long> {
    List<DeferredAnalysis> findByStatusOrderByCreatedAtAsc(String status);
}
