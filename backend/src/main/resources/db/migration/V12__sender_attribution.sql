-- Sender attribution trace + decision rationale for tasks and messages

ALTER TABLE tasks
    ADD COLUMN source_contact_id BIGINT NULL,
    ADD COLUMN source_sender_name VARCHAR(255) NULL,
    ADD COLUMN source_sender_identifier VARCHAR(255) NULL,
    ADD COLUMN sender_match_reason VARCHAR(64) NULL,
    ADD COLUMN decision_rationale TEXT NULL;

ALTER TABLE email_messages
    ADD COLUMN sender_match_reason VARCHAR(64) NULL,
    ADD COLUMN decision_rationale TEXT NULL;

ALTER TABLE whatsapp_messages
    ADD COLUMN sender_match_reason VARCHAR(64) NULL,
    ADD COLUMN decision_rationale TEXT NULL;
