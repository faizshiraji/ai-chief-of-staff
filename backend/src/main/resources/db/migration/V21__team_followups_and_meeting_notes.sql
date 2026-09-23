CREATE TABLE team_roster (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    contact_id BIGINT NOT NULL,
    group_type VARCHAR(32) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_team_roster_contact FOREIGN KEY (contact_id) REFERENCES contacts (id),
    CONSTRAINT uk_team_roster_contact_group UNIQUE (contact_id, group_type)
);

CREATE INDEX idx_team_roster_group ON team_roster (group_type, active, sort_order);

CREATE TABLE team_follow_up_items (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    contact_id BIGINT NOT NULL,
    group_type VARCHAR(32) NOT NULL,
    title VARCHAR(512) NOT NULL,
    detail TEXT,
    action_type VARCHAR(32) NOT NULL DEFAULT 'OTHER',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    due_at DATETIME(6),
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_team_follow_up_contact FOREIGN KEY (contact_id) REFERENCES contacts (id)
);

CREATE INDEX idx_team_follow_up_status ON team_follow_up_items (status, group_type, sort_order);
CREATE INDEX idx_team_follow_up_contact ON team_follow_up_items (contact_id, status);

ALTER TABLE calendar_events
    ADD COLUMN agenda TEXT NULL,
    ADD COLUMN minutes TEXT NULL;
