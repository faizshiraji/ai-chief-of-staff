ALTER TABLE team_follow_up_items
    ADD COLUMN calendar_event_id BIGINT NULL;

CREATE INDEX idx_team_follow_up_due ON team_follow_up_items (status, due_at);
