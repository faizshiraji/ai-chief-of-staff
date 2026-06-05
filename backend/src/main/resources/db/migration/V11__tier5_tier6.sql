-- Tier 5: audit trail + AI feedback
CREATE TABLE IF NOT EXISTS audit_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    actor VARCHAR(64) NOT NULL DEFAULT 'system',
    entity_type VARCHAR(32),
    entity_id BIGINT,
    summary VARCHAR(512),
    detail TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_audit_type (event_type),
    KEY idx_audit_created (created_at),
    KEY idx_audit_entity (entity_type, entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_feedback (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    message_record_id BIGINT,
    message_source VARCHAR(16),
    task_id BIGINT,
    feedback_type VARCHAR(32) NOT NULL,
    reason TEXT,
    original_urgency VARCHAR(16),
    corrected_urgency VARCHAR(16),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_feedback_task (task_id),
    KEY idx_feedback_message (message_record_id, message_source)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Tier 6: cost limits + reliability / fail-safe settings
CREATE TABLE IF NOT EXISTS cost_settings (
    id BIGINT NOT NULL PRIMARY KEY DEFAULT 1,
    daily_limit_usd DECIMAL(10, 4),
    monthly_limit_usd DECIMAL(10, 4),
    alert_enabled BIT(1) NOT NULL DEFAULT 1,
    alert_threshold_pct INT NOT NULL DEFAULT 80,
    enforce_mode VARCHAR(16) NOT NULL DEFAULT 'WARN',
    realtime_starred_override BIT(1) NOT NULL DEFAULT 1,
    smart_extract_enabled BIT(1) NOT NULL DEFAULT 1,
    updated_at DATETIME(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO cost_settings (id) VALUES (1);

CREATE TABLE IF NOT EXISTS reliability_settings (
    id BIGINT NOT NULL PRIMARY KEY DEFAULT 1,
    pause_ai BIT(1) NOT NULL DEFAULT 0,
    queue_on_api_failure BIT(1) NOT NULL DEFAULT 1,
    exchange_alert_enabled BIT(1) NOT NULL DEFAULT 1,
    exchange_stale_minutes INT NOT NULL DEFAULT 5,
    whatsapp_retry_enabled BIT(1) NOT NULL DEFAULT 1,
    updated_at DATETIME(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO reliability_settings (id) VALUES (1);

ALTER TABLE contacts ADD COLUMN starred BIT(1) NOT NULL DEFAULT 0;
