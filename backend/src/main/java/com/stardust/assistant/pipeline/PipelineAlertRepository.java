package com.stardust.assistant.pipeline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PipelineAlertRepository extends JpaRepository<PipelineAlert, Long> {
    Optional<PipelineAlert> findByAlertKey(String alertKey);
}
