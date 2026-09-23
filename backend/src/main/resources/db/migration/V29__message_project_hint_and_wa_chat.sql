-- Phase 6: message project_hint + WhatsApp chat metadata for group conversations.
ALTER TABLE email_messages
    ADD COLUMN project_hint VARCHAR(80) NULL;

ALTER TABLE whatsapp_messages
    ADD COLUMN project_hint VARCHAR(80) NULL,
    ADD COLUMN chat_id VARCHAR(128) NULL,
    ADD COLUMN is_group BIT(1) NULL;

CREATE INDEX idx_wa_chat_id ON whatsapp_messages (chat_id);
