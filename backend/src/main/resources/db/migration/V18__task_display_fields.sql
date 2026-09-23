ALTER TABLE tasks
    ADD COLUMN summary TEXT NULL,
    ADD COLUMN summary_bn TEXT NULL,
    ADD COLUMN suggested_action VARCHAR(64) NULL,
    ADD COLUMN action_detail_bn TEXT NULL,
    ADD COLUMN source_received_at DATETIME(6) NULL;
