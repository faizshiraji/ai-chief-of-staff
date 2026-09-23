CREATE TABLE calendar_event_attendees (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    contact_id BIGINT NOT NULL,
    priority INT NULL,
    KEY idx_calendar_attendee_event (event_id),
    KEY idx_calendar_attendee_contact (contact_id),
    CONSTRAINT fk_calendar_attendee_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO calendar_event_attendees (event_id, contact_id, priority)
SELECT id, contact_id, NULL
FROM calendar_events
WHERE contact_id IS NOT NULL;
