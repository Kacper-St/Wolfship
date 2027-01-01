CREATE TABLE delivery_codes (
    id              UUID PRIMARY KEY,
    task_id         UUID NOT NULL REFERENCES tasks (id),
    code_hash       VARCHAR(255) NOT NULL,
    valid_on        DATE NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    issued_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    revoked_at      TIMESTAMP(6) WITH TIME ZONE,
    used_at         TIMESTAMP(6) WITH TIME ZONE
);
CREATE UNIQUE INDEX uq_delivery_codes_active ON delivery_codes (task_id)
    WHERE revoked_at IS NULL AND used_at IS NULL;
