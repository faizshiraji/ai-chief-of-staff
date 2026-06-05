package com.stardust.assistant.calendar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class MeetingPrepScheduler {

    private final MeetingPrepService meetingPrepService;

    @Value("${app.calendar.prep.enabled:true}")
    private boolean enabled;

    @Value("${app.calendar.prep.minutes-before:30}")
    private int minutesBefore;

    @Scheduled(fixedRate = 300000)
    public void createPrepDrafts() {
        if (!enabled) return;
        int created = meetingPrepService.ensurePrepDrafts(minutesBefore);
        if (created > 0) {
            log.info("Created {} meeting prep draft(s) — no messages sent", created);
        }
    }

    @Scheduled(fixedRate = 600000)
    public void createPostMeetingDrafts() {
        if (!enabled) return;
        int created = meetingPrepService.ensurePostMeetingNoteDrafts();
        if (created > 0) {
            log.info("Created {} post-meeting note draft(s)", created);
        }
    }
}
