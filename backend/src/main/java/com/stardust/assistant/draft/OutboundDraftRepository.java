package com.stardust.assistant.draft;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OutboundDraftRepository extends JpaRepository<OutboundDraft, Long> {
    List<OutboundDraft> findByStatusInOrderByUpdatedAtDesc(List<DraftStatus> statuses);
    List<OutboundDraft> findByTaskIdOrderByCreatedAtAsc(Long taskId);
    List<OutboundDraft> findByTaskIdInOrderByTaskIdAscCreatedAtAsc(Collection<Long> taskIds);
    List<OutboundDraft> findByMessageRecordIdAndMessageSourceOrderByCreatedAtDesc(Long messageRecordId, String messageSource);
    Optional<OutboundDraft> findFirstByMessageRecordIdAndMessageSourceAndDraftTypeAndStatusIn(
        Long messageRecordId, String messageSource, DraftType draftType, List<DraftStatus> statuses);
    Optional<OutboundDraft> findFirstByCalendarEventIdAndDraftTypeAndStatusIn(
        Long calendarEventId, DraftType draftType, List<DraftStatus> statuses);

    List<OutboundDraft> findByStatusOrderByUpdatedAtDesc(DraftStatus status);
}
