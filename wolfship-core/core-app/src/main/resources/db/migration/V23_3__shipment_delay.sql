ALTER TABLE shipments
    ADD COLUMN delayed_at TIMESTAMP(6) WITH TIME ZONE;

CREATE INDEX idx_shipments_overdue ON shipments (promised_delivery_date)
    WHERE delayed_at IS NULL;
