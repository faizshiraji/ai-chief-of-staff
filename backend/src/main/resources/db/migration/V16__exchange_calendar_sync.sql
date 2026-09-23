ALTER TABLE calendar_events
    ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'MANUAL' AFTER event_type,
    ADD COLUMN external_id VARCHAR(255) NULL AFTER source,
    ADD COLUMN mailbox_email VARCHAR(255) NULL AFTER external_id,
    ADD KEY idx_calendar_source_mailbox (source, mailbox_email),
    ADD UNIQUE KEY uk_calendar_exchange_item (source, mailbox_email, external_id);

ALTER TABLE exchange_settings
    ADD COLUMN calendar_last_sync_at DATETIME(6) NULL AFTER last_error,
    ADD COLUMN calendar_last_error VARCHAR(1024) NULL AFTER calendar_last_sync_at;
