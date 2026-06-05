package com.stardust.assistant.calendar;

import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarTaskService {

    private final CalendarEventRepository calendarEventRepository;
    private final TaskRepository taskRepository;

    @Transactional
    public int ensureTasksForUpcomingEvents() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowEnd = now.plusHours(24);
        List<CalendarEvent> upcoming = calendarEventRepository.findInRange(now, windowEnd, null, null);

        int created = 0;
        for (CalendarEvent event : upcoming) {
            if (taskRepository.findByCalendarEventId(event.getId()).isPresent()) continue;

            Task task = new Task();
            task.setCalendarEventId(event.getId());
            task.setTitle("Calendar: " + event.getTitle());
            task.setActionDetail(event.getDescription() != null ? event.getDescription()
                : "Prepare for upcoming " + event.getEventType().name().toLowerCase());
            task.setUrgency("MEDIUM");
            task.setStatus("PENDING");
            task.setReminderLabel("Upcoming: " + event.getTitle());
            task.setReminderAt(event.getStartAt().minusMinutes(
                event.getReminderMinutes() != null ? event.getReminderMinutes() : 30));
            task.setCreatedAt(LocalDateTime.now());
            taskRepository.save(task);
            created++;
            log.info("Auto-created task for calendar event #{} — {}", event.getId(), event.getTitle());
        }
        return created;
    }
}
