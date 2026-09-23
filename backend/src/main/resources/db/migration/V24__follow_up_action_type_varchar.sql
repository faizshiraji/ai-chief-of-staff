-- Keep action types flexible (GET_UPDATE and future values)
ALTER TABLE team_follow_up_items
    MODIFY COLUMN action_type VARCHAR(32) NOT NULL DEFAULT 'DISCUSSION';
