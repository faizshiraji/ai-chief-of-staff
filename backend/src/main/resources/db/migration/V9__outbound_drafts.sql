CREATE TABLE outbound_drafts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    draft_type VARCHAR(32) NOT NULL,
    message_record_id BIGINT,
    message_source VARCHAR(16),
    task_id BIGINT,
    calendar_event_id BIGINT,
    recipient_contact_id BIGINT,
    recipient_name VARCHAR(255),
    recipient_phone VARCHAR(64),
    recipient_email VARCHAR(255),
    channel VARCHAR(16) NOT NULL DEFAULT 'WHATSAPP',
    subject VARCHAR(500),
    body TEXT NOT NULL,
    context_bundle TEXT,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    sent_at DATETIME(6),
    sent_by VARCHAR(64) DEFAULT 'manual',
    last_error VARCHAR(500)
);

CREATE INDEX idx_outbound_drafts_status ON outbound_drafts(status);
CREATE INDEX idx_outbound_drafts_task ON outbound_drafts(task_id);
CREATE INDEX idx_outbound_drafts_message ON outbound_drafts(message_record_id, message_source);
