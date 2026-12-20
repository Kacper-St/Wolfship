ALTER TABLE shipments
    ADD COLUMN promised_delivery_date DATE;

UPDATE shipments
SET promised_delivery_date = (created_at AT TIME ZONE 'Europe/Warsaw')::date + 2;

ALTER TABLE shipments
    ALTER COLUMN promised_delivery_date SET NOT NULL;
