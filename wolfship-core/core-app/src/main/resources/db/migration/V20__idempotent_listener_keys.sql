ALTER TABLE tasks ADD CONSTRAINT uq_tasks_shipment_sequence UNIQUE (shipment_id, sequence_order);
ALTER TABLE tracking_events ADD COLUMN event_id UUID;
ALTER TABLE tracking_events ADD CONSTRAINT uq_tracking_events_event UNIQUE (event_id);
