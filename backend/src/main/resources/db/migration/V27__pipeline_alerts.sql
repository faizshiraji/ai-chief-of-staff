CREATE TABLE IF NOT EXISTS pipeline_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_key VARCHAR(64) NOT NULL,
    last_sent_at DATETIME(6) NOT NULL,
    last_status VARCHAR(16) NULL,
    last_detail VARCHAR(500) NULL,
    updated_at DATETIME(6) NULL,
    UNIQUE KEY uk_pipeline_alert_key (alert_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
