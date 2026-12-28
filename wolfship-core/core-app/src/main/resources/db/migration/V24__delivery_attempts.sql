ALTER TABLE tasks RENAME COLUMN receiver_email TO recipient_email;
ALTER TABLE tasks
    ADD COLUMN direction     VARCHAR(20) NOT NULL DEFAULT 'OUTBOUND',
    ADD COLUMN scheduled_for DATE;

CREATE TABLE delivery_attempts (
    id                    UUID PRIMARY KEY,
    task_id               UUID NOT NULL REFERENCES tasks (id),
    shipment_id           UUID NOT NULL,
    courier_id            UUID NOT NULL REFERENCES couriers (id),
    direction             VARCHAR(20) NOT NULL,
    attempt_number        INTEGER NOT NULL CHECK (attempt_number > 0),
    reason                VARCHAR(50) NOT NULL,
    note                  VARCHAR(500),
    requires_intervention BOOLEAN NOT NULL DEFAULT FALSE,
    attempted_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_delivery_attempts UNIQUE (shipment_id, direction, attempt_number)
);
