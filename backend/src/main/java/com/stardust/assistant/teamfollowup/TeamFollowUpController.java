package com.stardust.assistant.teamfollowup;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/team-follow-ups")
@RequiredArgsConstructor
@Tag(name = "Team Follow-ups", description = "Configurable team / cross-team roster and follow-up checklist")
public class TeamFollowUpController {

    private final TeamFollowUpService service;

    @GetMapping("/roster")
    @Operation(summary = "List active roster members")
    public List<TeamRosterMemberDto> listRoster(@RequestParam(required = false) TeamGroupType groupType) {
        return service.listRoster(groupType);
    }

    @PutMapping("/roster")
    @Operation(summary = "Replace roster for a group (MY_TEAM or CROSS_TEAM)")
    public List<TeamRosterMemberDto> upsertRoster(@RequestBody TeamRosterUpsertRequest request) {
        return service.upsertRoster(request);
    }

    @PostMapping("/roster")
    @Operation(summary = "Add one roster member")
    public TeamRosterMemberDto addRosterMember(@RequestBody Map<String, Object> body) {
        Long contactId = body.get("contactId") instanceof Number n ? n.longValue() : null;
        TeamGroupType groupType = body.get("groupType") != null
            ? TeamGroupType.valueOf(String.valueOf(body.get("groupType")))
            : null;
        return service.addRosterMember(contactId, groupType);
    }

    @DeleteMapping("/roster/{id}")
    @Operation(summary = "Remove roster member")
    public void removeRosterMember(@PathVariable Long id) {
        service.removeRosterMember(id);
    }

    @GetMapping("/items")
    @Operation(summary = "List follow-up items")
    public List<TeamFollowUpItemDto> listItems(
        @RequestParam(required = false) FollowUpItemStatus status,
        @RequestParam(required = false) TeamGroupType groupType
    ) {
        return service.listItems(status, groupType);
    }

    @PostMapping("/items")
    @Operation(summary = "Create follow-up item")
    public TeamFollowUpItemDto createItem(@RequestBody TeamFollowUpItemRequest request) {
        return service.createItem(request);
    }

    @PutMapping("/items/{id}")
    @Operation(summary = "Update follow-up item")
    public TeamFollowUpItemDto updateItem(@PathVariable Long id, @RequestBody TeamFollowUpItemRequest request) {
        return service.updateItem(id, request);
    }

    @PostMapping("/items/{id}/done")
    @Operation(summary = "Mark follow-up done")
    public TeamFollowUpItemDto markDone(@PathVariable Long id) {
        return service.markDone(id);
    }

    @PostMapping("/items/{id}/reopen")
    @Operation(summary = "Reopen a completed follow-up")
    public TeamFollowUpItemDto reopenItem(@PathVariable Long id) {
        return service.reopenItem(id);
    }

    @GetMapping("/items/recently-done")
    @Operation(summary = "List recently completed follow-ups (for undo)")
    public List<TeamFollowUpItemDto> listRecentlyDone() {
        return service.listRecentlyDone();
    }

    @DeleteMapping("/items/{id}")
    @Operation(summary = "Delete follow-up item")
    public void deleteItem(@PathVariable Long id) {
        service.deleteItem(id);
    }
}
