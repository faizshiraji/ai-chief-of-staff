package com.stardust.assistant.register;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RegisterRunRepository extends JpaRepository<RegisterRun, Long> {

    @Query("select max(r.runAt) from RegisterRun r where r.runType = :runType")
    Optional<LocalDateTime> findLatestRunAt(@Param("runType") String runType);
}
