-- Phase 7g: conversation embeddings for project register clustering
CREATE TABLE IF NOT EXISTS conv_embeddings (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    conv_key VARCHAR(128) NOT NULL,
    model_version VARCHAR(40) NULL,
    dims INT NULL,
    embedding BLOB NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_conv_embeddings_key (conv_key),
    KEY idx_conv_embeddings_updated (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
