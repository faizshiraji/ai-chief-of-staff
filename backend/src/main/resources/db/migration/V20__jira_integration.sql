CREATE TABLE jira_settings (
    id BIGINT PRIMARY KEY,
    site_url VARCHAR(512),
    account_email VARCHAR(255),
    api_token VARCHAR(512),
    project_keys VARCHAR(512),
    my_account_email VARCHAR(255),
    stale_days INT NOT NULL DEFAULT 3,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    last_sync_at DATETIME(6),
    last_error TEXT,
    updated_at DATETIME(6)
);

INSERT INTO jira_settings (id, stale_days, enabled)
VALUES (1, 3, FALSE);

CREATE TABLE jira_issues (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    issue_key VARCHAR(32) NOT NULL,
    issue_id VARCHAR(64),
    project_key VARCHAR(32),
    summary VARCHAR(512),
    status VARCHAR(128),
    status_category VARCHAR(64),
    priority VARCHAR(64),
    issue_type VARCHAR(64),
    assignee_account_id VARCHAR(128),
    assignee_email VARCHAR(255),
    assignee_display_name VARCHAR(255),
    assignee_contact_id BIGINT,
    due_date DATE,
    jira_created_at DATETIME(6),
    jira_updated_at DATETIME(6),
    last_comment_at DATETIME(6),
    last_comment_preview TEXT,
    jira_url VARCHAR(512),
    task_id BIGINT,
    synced_at DATETIME(6),
    UNIQUE KEY uk_jira_issues_key (issue_key),
    KEY idx_jira_issues_assignee_contact (assignee_contact_id),
    KEY idx_jira_issues_updated (jira_updated_at),
    KEY idx_jira_issues_status_category (status_category),
    KEY idx_jira_issues_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE contacts ADD COLUMN jira_account_id VARCHAR(128);
CREATE INDEX idx_contacts_jira_account ON contacts (jira_account_id);

ALTER TABLE tasks ADD COLUMN jira_issue_key VARCHAR(32);
CREATE INDEX idx_tasks_jira_issue_key ON tasks (jira_issue_key);
