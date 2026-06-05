package com.stardust.assistant.note;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NoteRepository extends JpaRepository<Note, Long> {

    List<Note> findTop50ByOrderByCreatedAtDesc();

    List<Note> findByContactIdOrderByCreatedAtDesc(Long contactId, Pageable pageable);

    List<Note> findByContactIdIsNullOrderByCreatedAtDesc(Pageable pageable);

    List<Note> findByMessageSourceAndMessageRecordIdOrderByCreatedAtDesc(MessageSource messageSource, Long messageRecordId, Pageable pageable);

    @Query("""
        select n from Note n
        where (:contactId is null or n.contactId = :contactId)
          and (:messageSource is null or n.messageSource = :messageSource)
          and (:messageRecordId is null or n.messageRecordId = :messageRecordId)
          and (:q is null or n.content like concat('%', :q, '%') or n.title like concat('%', :q, '%'))
        order by n.createdAt desc
        """)
    List<Note> search(
        @Param("contactId") Long contactId,
        @Param("messageSource") MessageSource messageSource,
        @Param("messageRecordId") Long messageRecordId,
        @Param("q") String q,
        Pageable pageable
    );
}

