-- Phase 7h: extend ai_feedback for field-level corrections (additive nullable)
ALTER TABLE ai_feedback
    ADD COLUMN target_type VARCHAR(32) NULL,
    ADD COLUMN target_id BIGINT NULL,
    ADD COLUMN field VARCHAR(64) NULL,
    ADD COLUMN old_value VARCHAR(512) NULL,
    ADD COLUMN new_value VARCHAR(512) NULL;

CREATE INDEX idx_feedback_target ON ai_feedback (target_type, target_id);
