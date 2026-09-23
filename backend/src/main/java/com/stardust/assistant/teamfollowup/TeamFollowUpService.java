package com.stardust.assistant.teamfollowup;

import com.stardust.assistant.actioncenter.ActionItemDto;
import com.stardust.assistant.calendar.CalendarEvent;
import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.calendar.CalendarEventSource;
import com.stardust.assistant.calendar.CalendarEventType;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TeamFollowUpService {

    private final TeamRosterRepository rosterRepository;
    private final TeamFollowUpItemRepository itemRepository;
    private final ContactRepository contactRepository;
    private final CalendarEventRepository calendarEventRepository;

    public List<TeamRosterMemberDto> listRoster(TeamGroupType groupType) {
        List<TeamRosterEntry> entries = groupType == null
            ? rosterRepository.findByActiveTrueOrderByGroupTypeAscSortOrderAscIdAsc()
            : rosterRepository.findByGroupTypeAndActiveTrueOrderBySortOrderAscIdAsc(groupType);
        return entries.stream().map(this::toRosterDto).toList();
    }

    @Transactional
    public List<TeamRosterMemberDto> upsertRoster(TeamRosterUpsertRequest request) {
        if (request.getGroupType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "groupType is required");
        }
        TeamGroupType groupType = request.getGroupType();
        List<Long> contactIds = request.getContactIds() == null ? List.of() : request.getContactIds().stream()
            .filter(Objects::nonNull)
            .distinct()
            .toList();

        for (Long contactId : contactIds) {
            contactRepository.findById(contactId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contact not found: " + contactId));
        }

        Map<Long, TeamRosterEntry> existingByContact = rosterRepository
            .findByGroupTypeAndActiveTrueOrderBySortOrderAscIdAsc(groupType).stream()
            .collect(Collectors.toMap(TeamRosterEntry::getContactId, e -> e, (a, b) -> a, LinkedHashMap::new));

        for (Long contactId : contactIds) {
            TeamRosterEntry entry = rosterRepository.findByContactIdAndGroupType(contactId, groupType)
                .orElseGet(() -> {
                    TeamRosterEntry created = new TeamRosterEntry();
                    created.setContactId(contactId);
                    created.setGroupType(groupType);
                    return created;
                });
            entry.setActive(true);
            entry.setSortOrder(contactIds.indexOf(contactId));
            rosterRepository.save(entry);
            existingByContact.remove(contactId);
        }

        for (TeamRosterEntry leftover : existingByContact.values()) {
            leftover.setActive(false);
            rosterRepository.save(leftover);
        }

        return listRoster(groupType);
    }

    @Transactional
    public TeamRosterMemberDto addRosterMember(Long contactId, TeamGroupType groupType) {
        if (contactId == null || groupType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "contactId and groupType are required");
        }
        contactRepository.findById(contactId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contact not found"));

        TeamRosterEntry entry = rosterRepository.findByContactIdAndGroupType(contactId, groupType)
            .orElseGet(() -> {
                TeamRosterEntry created = new TeamRosterEntry();
                created.setContactId(contactId);
                created.setGroupType(groupType);
                created.setSortOrder(rosterRepository
                    .findByGroupTypeAndActiveTrueOrderBySortOrderAscIdAsc(groupType).size());
                return created;
            });
        entry.setActive(true);
        return toRosterDto(rosterRepository.save(entry));
    }

    @Transactional
    public void removeRosterMember(Long id) {
        TeamRosterEntry entry = rosterRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Roster member not found"));
        entry.setActive(false);
        rosterRepository.save(entry);
    }

    public List<TeamFollowUpItemDto> listItems(FollowUpItemStatus status, TeamGroupType groupType) {
        FollowUpItemStatus effective = status != null ? status : FollowUpItemStatus.OPEN;
        List<TeamFollowUpItem> items = groupType == null
            ? itemRepository.findByStatusOrderByGroupTypeAscSortOrderAscIdAsc(effective)
            : itemRepository.findByStatusAndGroupTypeOrderBySortOrderAscIdAsc(effective, groupType);
        return items.stream().map(this::toItemDto).toList();
    }

    public List<ActionItemDto> buildActionItems() {
        List<ActionItemDto> out = new ArrayList<>();
        for (TeamFollowUpItem item : itemRepository.findByStatusOrderByGroupTypeAscSortOrderAscIdAsc(FollowUpItemStatus.OPEN)) {
            out.add(toActionItem(item, "TEAM_FOLLOW_UP"));
        }
        return out;
    }

    public List<ActionItemDto> buildDueReminderItems() {
        List<ActionItemDto> out = new ArrayList<>();
        for (TeamFollowUpItem item : itemRepository.findByStatusAndDueAtLessThanEqualOrderByDueAtAscIdAsc(
            FollowUpItemStatus.OPEN, LocalDateTime.now())) {
            out.add(toActionItem(item, "TEAM_FOLLOW_UP_REMINDER"));
        }
        return out;
    }

    @Transactional
    public TeamFollowUpItemDto createItem(TeamFollowUpItemRequest request) {
        validateItemRequest(request, true);
        TeamFollowUpItem item = new TeamFollowUpItem();
        mapItem(item, request);
        item.setStatus(FollowUpItemStatus.OPEN);
        item = itemRepository.save(item);
        syncCalendarReminder(item);
        return toItemDto(itemRepository.save(item));
    }

    @Transactional
    public TeamFollowUpItemDto updateItem(Long id, TeamFollowUpItemRequest request) {
        TeamFollowUpItem item = itemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Follow-up not found"));
        validateItemRequest(request, false);
        mapItem(item, request);
        syncCalendarReminder(item);
        return toItemDto(itemRepository.save(item));
    }

    @Transactional
    public TeamFollowUpItemDto markDone(Long id) {
        TeamFollowUpItem item = itemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Follow-up not found"));
        item.setStatus(FollowUpItemStatus.DONE);
        // Leave linked calendar reminder event for history
        return toItemDto(itemRepository.save(item));
    }

    @Transactional
    public TeamFollowUpItemDto reopenItem(Long id) {
        TeamFollowUpItem item = itemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Follow-up not found"));
        if (item.getStatus() != FollowUpItemStatus.DONE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Follow-up is not marked done");
        }
        item.setStatus(FollowUpItemStatus.OPEN);
        syncCalendarReminder(item);
        return toItemDto(itemRepository.save(item));
    }

    public List<TeamFollowUpItemDto> listRecentlyDone() {
        return itemRepository.findTop20ByStatusOrderByUpdatedAtDesc(FollowUpItemStatus.DONE).stream()
            .map(this::toItemDto)
            .toList();
    }

    @Transactional
    public void deleteItem(Long id) {
        TeamFollowUpItem item = itemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Follow-up not found"));
        Long calendarEventId = item.getCalendarEventId();
        itemRepository.delete(item);
        if (calendarEventId != null) {
            calendarEventRepository.findById(calendarEventId).ifPresent(event -> {
                if (event.getSource() == CalendarEventSource.MANUAL
                    && event.getEventType() == CalendarEventType.REMINDER) {
                    calendarEventRepository.delete(event);
                }
            });
        }
    }

    private void syncCalendarReminder(TeamFollowUpItem item) {
        if (item.getDueAt() == null) {
            if (item.getCalendarEventId() != null) {
                Long calendarEventId = item.getCalendarEventId();
                item.setCalendarEventId(null);
                calendarEventRepository.findById(calendarEventId).ifPresent(event -> {
                    if (event.getSource() == CalendarEventSource.MANUAL
                        && event.getEventType() == CalendarEventType.REMINDER) {
                        calendarEventRepository.delete(event);
                    }
                });
            }
            return;
        }

        Contact contact = contactRepository.findById(item.getContactId()).orElse(null);
        String person = contact != null && contact.getName() != null
            ? contact.getName()
            : "Contact #" + item.getContactId();
        String title = "Follow-up: " + item.getTitle() + " (" + person + ")";

        CalendarEvent event = item.getCalendarEventId() != null
            ? calendarEventRepository.findById(item.getCalendarEventId()).orElse(null)
            : null;
        if (event == null) {
            event = new CalendarEvent();
            event.setSource(CalendarEventSource.MANUAL);
            event.setEventType(CalendarEventType.REMINDER);
        } else if (event.getSource() != CalendarEventSource.MANUAL) {
            event = new CalendarEvent();
            event.setSource(CalendarEventSource.MANUAL);
            event.setEventType(CalendarEventType.REMINDER);
        }

        event.setEventType(CalendarEventType.REMINDER);
        event.setTitle(title);
        event.setDescription(item.getDetail());
        event.setStartAt(item.getDueAt());
        event.setEndAt(item.getDueAt().plusMinutes(15));
        event.setAllDay(false);
        event.setContactId(item.getContactId());
        event.setReminderMinutes(0);
        CalendarEvent saved = calendarEventRepository.save(event);
        item.setCalendarEventId(saved.getId());
    }

    private ActionItemDto toActionItem(TeamFollowUpItem item, String type) {
        ActionItemDto dto = new ActionItemDto();
        dto.setType(type);
        dto.setId(item.getId());
        dto.setTitle(item.getTitle());
        Contact contact = contactRepository.findById(item.getContactId()).orElse(null);
        String name = contact != null && contact.getName() != null ? contact.getName() : "Contact #" + item.getContactId();
        String action = item.getActionType() != null ? item.getActionType().name() : "DISCUSSION";
        String group = item.getGroupType() != null ? item.getGroupType().name() : "";
        dto.setSubtitle(name + " · " + actionLabel(action) + (item.getDetail() != null && !item.getDetail().isBlank()
            ? " — " + truncate(item.getDetail(), 80) : ""));
        dto.setStatus(item.getStatus().name());
        dto.setRoute("/action-center");
        dto.setTimestamp(item.getDueAt() != null ? item.getDueAt() : item.getCreatedAt());
        dto.setContactId(item.getContactId());
        dto.setPersonName(name);
        dto.setActionType(action);
        dto.setGroupType(group);
        return dto;
    }

    private void validateItemRequest(TeamFollowUpItemRequest request, boolean create) {
        if (create && request.getContactId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "contactId is required");
        }
        if (create && request.getGroupType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "groupType is required");
        }
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title is required");
        }
        if (request.getContactId() != null) {
            contactRepository.findById(request.getContactId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contact not found"));
        }
    }

    private void mapItem(TeamFollowUpItem item, TeamFollowUpItemRequest request) {
        if (request.getContactId() != null) item.setContactId(request.getContactId());
        if (request.getGroupType() != null) item.setGroupType(request.getGroupType());
        item.setTitle(request.getTitle().trim());
        item.setDetail(trimOrNull(request.getDetail()));
        item.setActionType(request.getActionType() != null ? request.getActionType() : FollowUpActionType.DISCUSSION);
        item.setDueAt(request.getDueAt());
        if (request.getSortOrder() != null) item.setSortOrder(request.getSortOrder());
    }

    private TeamRosterMemberDto toRosterDto(TeamRosterEntry entry) {
        TeamRosterMemberDto dto = new TeamRosterMemberDto();
        dto.setId(entry.getId());
        dto.setContactId(entry.getContactId());
        dto.setGroupType(entry.getGroupType());
        dto.setSortOrder(entry.getSortOrder());
        dto.setActive(entry.isActive());
        contactRepository.findById(entry.getContactId()).ifPresent(c -> {
            dto.setContactName(c.getName());
            dto.setContactRole(c.getRole());
        });
        return dto;
    }

    private TeamFollowUpItemDto toItemDto(TeamFollowUpItem item) {
        TeamFollowUpItemDto dto = new TeamFollowUpItemDto();
        dto.setId(item.getId());
        dto.setContactId(item.getContactId());
        dto.setGroupType(item.getGroupType());
        dto.setTitle(item.getTitle());
        dto.setDetail(item.getDetail());
        dto.setActionType(item.getActionType());
        dto.setStatus(item.getStatus());
        dto.setDueAt(item.getDueAt());
        dto.setCalendarEventId(item.getCalendarEventId());
        dto.setSortOrder(item.getSortOrder());
        dto.setCreatedAt(item.getCreatedAt());
        dto.setUpdatedAt(item.getUpdatedAt());
        contactRepository.findById(item.getContactId()).ifPresent(c -> {
            dto.setContactName(c.getName());
            dto.setContactRole(c.getRole());
        });
        return dto;
    }

    private static String actionLabel(String action) {
        return switch (action) {
            case "EMAIL" -> "Email reply";
            case "DISCUSSION" -> "Discussion";
            case "CALL" -> "Call";
            case "ASK" -> "Ask";
            case "DO_NOW" -> "Do now";
            case "WILL_PROVIDE" -> "Will provide";
            case "GET_UPDATE" -> "Get update";
            default -> action != null ? action : "Discussion";
        };
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
