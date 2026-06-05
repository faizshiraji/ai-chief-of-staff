-- Baseline: contacts and exchange_settings (may already exist from earlier Hibernate runs)
CREATE TABLE IF NOT EXISTS contacts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255),
    email VARCHAR(255),
    phone VARCHAR(255),
    priority INT NOT NULL DEFAULT 3,
    role VARCHAR(255),
    relationship VARCHAR(255),
    tags VARCHAR(512),
    active BIT(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS exchange_settings (
    id BIGINT NOT NULL PRIMARY KEY,
    email VARCHAR(255),
    username VARCHAR(255),
    password VARCHAR(512),
    connection_type VARCHAR(32) DEFAULT 'EWS',
    exchange_server VARCHAR(255),
    imap_host VARCHAR(255),
    imap_port INT DEFAULT 993,
    use_ssl BIT(1) DEFAULT 1,
    domain VARCHAR(255),
    enabled BIT(1) DEFAULT 0,
    last_success_at DATETIME(6),
    last_error VARCHAR(1024)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
