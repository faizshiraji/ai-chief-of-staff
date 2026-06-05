package com.stardust.assistant.memory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ContactMemoryRepository extends JpaRepository<ContactMemory, Long> {
    Optional<ContactMemory> findByContactId(Long contactId);
    List<ContactMemory> findByBriefRefreshedAtBeforeOrBriefRefreshedAtIsNull(LocalDateTime before);
}
