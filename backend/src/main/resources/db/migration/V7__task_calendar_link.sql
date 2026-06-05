ALTER TABLE tasks
    ADD COLUMN calendar_event_id BIGINT NULL,
    ADD KEY idx_tasks_calendar (calendar_event_id);
