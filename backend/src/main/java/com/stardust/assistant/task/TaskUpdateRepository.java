package com.stardust.assistant.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskUpdateRepository extends JpaRepository<TaskUpdate, Long> {
    List<TaskUpdate> findByTaskIdOrderByCreatedAtDesc(Long taskId);
}
