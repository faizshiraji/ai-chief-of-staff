package com.stardust.assistant.teamfollowup;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamRosterRepository extends JpaRepository<TeamRosterEntry, Long> {
    List<TeamRosterEntry> findByActiveTrueOrderByGroupTypeAscSortOrderAscIdAsc();

    List<TeamRosterEntry> findByGroupTypeAndActiveTrueOrderBySortOrderAscIdAsc(TeamGroupType groupType);

    Optional<TeamRosterEntry> findByContactIdAndGroupType(Long contactId, TeamGroupType groupType);
}
