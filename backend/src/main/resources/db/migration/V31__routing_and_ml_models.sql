-- Phase 7b: routing attribution columns + ml_models registry (additive, nullable)

ALTER TABLE email_messages
    ADD COLUMN routed_to VARCHAR(12) NULL,
    ADD COLUMN ml_urgency VARCHAR(20) NULL,
    ADD COLUMN ml_action VARCHAR(30) NULL,
    ADD COLUMN ml_confidence DECIMAL(4, 3) NULL,
    ADD COLUMN ml_model_version VARCHAR(40) NULL,
    ADD COLUMN skip_reason VARCHAR(40) NULL;

ALTER TABLE whatsapp_messages
    ADD COLUMN routed_to VARCHAR(12) NULL,
    ADD COLUMN ml_urgency VARCHAR(20) NULL,
    ADD COLUMN ml_action VARCHAR(30) NULL,
    ADD COLUMN ml_confidence DECIMAL(4, 3) NULL,
    ADD COLUMN ml_model_version VARCHAR(40) NULL,
    ADD COLUMN skip_reason VARCHAR(40) NULL;

CREATE INDEX idx_email_routed_analyzed ON email_messages (routed_to, analyzed_at);
CREATE INDEX idx_wa_routed_analyzed ON whatsapp_messages (routed_to, analyzed_at);

CREATE TABLE IF NOT EXISTS ml_models (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    version VARCHAR(40) NOT NULL,
    task VARCHAR(32) NOT NULL,
    trained_at DATETIME(6) NULL,
    train_rows INT NULL,
    test_rows INT NULL,
    metrics_json TEXT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE KEY uk_ml_models_version (version),
    KEY idx_ml_models_active (active),
    KEY idx_ml_models_task (task)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
