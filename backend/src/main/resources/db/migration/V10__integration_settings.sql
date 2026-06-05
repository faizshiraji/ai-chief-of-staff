CREATE TABLE claude_settings (
    id BIGINT PRIMARY KEY,
    api_key VARCHAR(512),
    api_url VARCHAR(512) NOT NULL DEFAULT 'https://api.anthropic.com/v1/messages',
    api_version VARCHAR(32) NOT NULL DEFAULT '2023-06-01',
    haiku_model VARCHAR(64) NOT NULL DEFAULT 'claude-haiku-4-5',
    sonnet_model VARCHAR(64) NOT NULL DEFAULT 'claude-sonnet-4-6',
    sonnet_priority_threshold INT NOT NULL DEFAULT 1,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at DATETIME(6)
);

INSERT INTO claude_settings (id, api_url, api_version, haiku_model, sonnet_model, sonnet_priority_threshold, enabled)
VALUES (1, 'https://api.anthropic.com/v1/messages', '2023-06-01', 'claude-haiku-4-5', 'claude-sonnet-4-6', 1, TRUE);

CREATE TABLE fcm_settings (
    id BIGINT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    service_account_json TEXT,
    web_api_key VARCHAR(256),
    project_id VARCHAR(128),
    messaging_sender_id VARCHAR(64),
    app_id VARCHAR(128),
    vapid_public_key VARCHAR(512),
    updated_at DATETIME(6)
);

INSERT INTO fcm_settings (id, enabled) VALUES (1, FALSE);
