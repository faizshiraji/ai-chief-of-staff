CREATE TABLE calendar_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    location VARCHAR(512),
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6),
    all_day BIT(1) NOT NULL DEFAULT 0,
    event_type VARCHAR(32) NOT NULL DEFAULT 'MEETING',
    contact_id BIGINT,
    reminder_minutes INT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    KEY idx_calendar_start (start_at),
    KEY idx_calendar_contact (contact_id),
    KEY idx_calendar_type (event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
