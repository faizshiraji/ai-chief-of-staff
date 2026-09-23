-- Phase 1: store terminal API error text and an optional Claude daily budget cap.
ALTER TABLE email_messages
    ADD COLUMN last_error VARCHAR(500) NULL;

ALTER TABLE whatsapp_messages
    ADD COLUMN last_error VARCHAR(500) NULL;

ALTER TABLE claude_settings
    ADD COLUMN daily_budget_usd DECIMAL(12, 4) NULL;
