ALTER TABLE shipments ADD COLUMN last_task_sequence INTEGER NOT NULL DEFAULT 0;
ALTER TABLE tracking_events ADD COLUMN occurred_at TIMESTAMP(6) WITH TIME ZONE;
UPDATE tracking_events SET occurred_at = created_at;
ALTER TABLE tracking_events ALTER COLUMN occurred_at SET NOT NULL;
CREATE INDEX idx_tracking_events_number_occurred ON tracking_events (tracking_number, occurred_at);
