ALTER TABLE tasks
    ADD COLUMN parent_task_id BIGINT NULL,
    ADD COLUMN outcome_summary TEXT NULL;

CREATE TABLE task_updates (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    update_type VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    related_task_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    KEY idx_task_updates_task (task_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
