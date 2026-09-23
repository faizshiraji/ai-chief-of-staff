package com.stardust.assistant.register;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConvDigestRepository extends JpaRepository<ConvDigest, Long> {
    Optional<ConvDigest> findByConvKey(String convKey);

    List<ConvDigest> findByLabeledAtIsNullOrderByLastAtDesc();

    List<ConvDigest> findByProjectHintIgnoreCaseOrderByLastAtDesc(String projectHint);

    List<ConvDigest> findByProjectHintIsNotNullOrderByLastAtDesc();
}
