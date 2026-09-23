-- Phase 2: backup deferred_analysis, remove duplicate (message_record_id, message_source) rows
-- keeping the highest id, then enforce uniqueness for upsert enqueue.

CREATE TABLE IF NOT EXISTS deferred_analysis_bak AS
SELECT * FROM deferred_analysis;

DELETE d
FROM deferred_analysis d
INNER JOIN (
    SELECT message_record_id, message_source, MAX(id) AS keep_id
    FROM deferred_analysis
    GROUP BY message_record_id, message_source
    HAVING COUNT(*) > 1
) keepers
  ON d.message_record_id = keepers.message_record_id
 AND d.message_source = keepers.message_source
 AND d.id <> keepers.keep_id;

ALTER TABLE deferred_analysis
    DROP INDEX idx_deferred_message,
    ADD UNIQUE KEY uk_deferred_message (message_record_id, message_source);
