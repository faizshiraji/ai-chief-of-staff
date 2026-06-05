CREATE TABLE user_preferences (
    id BIGINT PRIMARY KEY,
    working_hours_start VARCHAR(8) DEFAULT '09:00',
    working_hours_end VARCHAR(8) DEFAULT '18:00',
    timezone VARCHAR(64) DEFAULT 'Asia/Dhaka',
    escalation_rules TEXT,
    department_handlers TEXT,
    standing_instructions TEXT,
    communication_style VARCHAR(64) DEFAULT 'professional',
    internal_email_domains VARCHAR(512) DEFAULT 'stardusttelecom.com,cg-bd.com',
    updated_at DATETIME(6)
);

INSERT INTO user_preferences (id, standing_instructions, escalation_rules, department_handlers, updated_at)
VALUES (
    1,
    'Default working hours 9am-6pm Asia/Dhaka. Escalate finance/NMC/AMC items to tagged specialists.',
    'P1: respond within 2 hours. P2: same day. P3: within 24 hours. HIGH urgency → WhatsApp alert.',
    '{"finance":"pricing,finance,amc","nmc":"nmc,network","operations":"logistics,procurement"}',
    NOW(6)
);

CREATE TABLE contact_memories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contact_id BIGINT NOT NULL,
    relationship_brief TEXT,
    open_commitments TEXT,
    preferred_tone VARCHAR(64),
    last_interaction_summary VARCHAR(500),
    last_interaction_at DATETIME(6),
    message_count INT NOT NULL DEFAULT 0,
    high_urgency_count INT NOT NULL DEFAULT 0,
    last_urgency VARCHAR(16),
    typical_topics VARCHAR(500),
    brief_refreshed_at DATETIME(6),
    CONSTRAINT uk_contact_memory_contact UNIQUE (contact_id),
    CONSTRAINT fk_contact_memory_contact FOREIGN KEY (contact_id) REFERENCES contacts(id)
);

CREATE TABLE unknown_senders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source VARCHAR(16) NOT NULL,
    identifier VARCHAR(255) NOT NULL,
    display_name VARCHAR(255),
    sample_subject VARCHAR(500),
    sample_body TEXT,
    suggested_contact_id BIGINT,
    match_confidence DECIMAL(5, 2),
    match_reason VARCHAR(255),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    message_record_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    classified_at DATETIME(6),
    CONSTRAINT uk_unknown_sender UNIQUE (source, identifier)
);

CREATE INDEX idx_unknown_sender_status ON unknown_senders(status);
