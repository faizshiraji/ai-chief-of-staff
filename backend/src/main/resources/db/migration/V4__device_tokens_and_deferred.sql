CREATE TABLE IF NOT EXISTS device_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    token VARCHAR(512) NOT NULL,
    user_agent VARCHAR(512),
    created_at DATETIME(6) NOT NULL,
    last_used_at DATETIME(6),
    active BIT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uk_device_token (token(255))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS deferred_analysis (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    message_record_id BIGINT NOT NULL,
    message_source VARCHAR(16) NOT NULL,
    payload_json TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    batch_id VARCHAR(64),
    created_at DATETIME(6) NOT NULL,
    processed_at DATETIME(6),
    KEY idx_deferred_status (status),
    KEY idx_deferred_message (message_record_id, message_source)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
