ALTER TABLE tasks
    ADD COLUMN action_type VARCHAR(32) NULL,
    ADD COLUMN converted_at DATETIME NULL;
