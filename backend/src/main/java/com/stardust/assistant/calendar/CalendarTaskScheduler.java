package com.stardust.assistant.calendar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarTaskScheduler {

    private final CalendarTaskService calendarTaskService;

    @Scheduled(fixedRate = 3600000)
    public void ensureUpcomingEventTasks() {
        int created = calendarTaskService.ensureTasksForUpcomingEvents();
        if (created > 0) {
            log.info("Calendar task scheduler created {} task(s)", created);
        }
    }
}
