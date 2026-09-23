-- Align follow-up action types: OTHER -> WILL_PROVIDE; default DISCUSSION
UPDATE team_follow_up_items
SET action_type = 'WILL_PROVIDE'
WHERE action_type = 'OTHER';

ALTER TABLE team_follow_up_items
    MODIFY COLUMN action_type VARCHAR(32) NOT NULL DEFAULT 'DISCUSSION';
