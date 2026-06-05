CREATE TABLE notes (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,

    -- Optional link to a contact (for meeting notes / instructions about a person)
    contact_id BIGINT NULL,

    -- Optional link to a specific stored message
    message_source VARCHAR(16) NULL, -- 'EMAIL' or 'WHATSAPP'
    message_record_id BIGINT NULL,

    title VARCHAR(255) NULL,
    content TEXT NOT NULL,

    created_at DATETIME(6) NOT NULL,

    KEY idx_notes_contact (contact_id, created_at),
    KEY idx_notes_message (message_source, message_record_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

