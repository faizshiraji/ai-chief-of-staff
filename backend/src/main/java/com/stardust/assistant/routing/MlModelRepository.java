package com.stardust.assistant.routing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MlModelRepository extends JpaRepository<MlModel, Long> {
    Optional<MlModel> findByVersion(String version);
    Optional<MlModel> findFirstByTaskAndActiveTrueOrderByTrainedAtDesc(String task);
}
