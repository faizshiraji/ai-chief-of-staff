package com.stardust.assistant.teamfollowup;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TeamFollowUpItemRepository extends JpaRepository<TeamFollowUpItem, Long> {
    List<TeamFollowUpItem> findByStatusOrderByGroupTypeAscSortOrderAscIdAsc(FollowUpItemStatus status);

    List<TeamFollowUpItem> findByStatusAndGroupTypeOrderBySortOrderAscIdAsc(
        FollowUpItemStatus status, TeamGroupType groupType);

    List<TeamFollowUpItem> findByContactIdAndStatusOrderBySortOrderAscIdAsc(
        Long contactId, FollowUpItemStatus status);

    List<TeamFollowUpItem> findByStatusAndDueAtLessThanEqualOrderByDueAtAscIdAsc(
        FollowUpItemStatus status, LocalDateTime dueAt);

    List<TeamFollowUpItem> findTop20ByStatusOrderByUpdatedAtDesc(FollowUpItemStatus status);
}
