-- Phase 5: project register tables + optional Claude register model.
CREATE TABLE IF NOT EXISTS conv_digest (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    conv_key VARCHAR(255) NOT NULL,
    channel CHAR(1) NOT NULL,
    subject_norm VARCHAR(512) NULL,
    first_at DATETIME(6) NULL,
    last_at DATETIME(6) NULL,
    msg_count INT NOT NULL DEFAULT 0,
    people VARCHAR(255) NULL,
    digest VARCHAR(600) NULL,
    project_hint VARCHAR(80) NULL,
    hint_conf TINYINT NULL,
    labeled_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    UNIQUE KEY uk_conv_digest_key (conv_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS projects (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    aliases TEXT NULL,
    priority CHAR(2) NULL,
    status VARCHAR(10) NULL,
    start_at DATE NULL,
    last_update_at DATE NULL,
    last_update VARCHAR(200) NULL,
    next_action VARCHAR(150) NULL,
    owner_contact_id BIGINT NULL,
    jira_project_key VARCHAR(32) NULL,
    uncertain BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_at DATETIME(6) NULL,
    UNIQUE KEY uk_projects_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS register_runs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    run_type VARCHAR(32) NOT NULL,
    run_at DATETIME(6) NOT NULL,
    model VARCHAR(64) NULL,
    input_tokens INT NOT NULL DEFAULT 0,
    output_tokens INT NOT NULL DEFAULT 0,
    cost_usd DECIMAL(12, 6) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE claude_settings
    ADD COLUMN register_model VARCHAR(64) NULL;
