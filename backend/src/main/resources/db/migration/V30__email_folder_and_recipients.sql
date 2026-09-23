ALTER TABLE email_messages
    ADD COLUMN folder VARCHAR(16) NOT NULL DEFAULT 'INBOX',
    ADD COLUMN direction VARCHAR(16) NOT NULL DEFAULT 'INBOUND',
    ADD COLUMN to_emails VARCHAR(512) NULL;

CREATE INDEX idx_email_folder_received ON email_messages (folder, received_at);
