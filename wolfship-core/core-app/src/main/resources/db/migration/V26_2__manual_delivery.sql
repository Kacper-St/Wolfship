ALTER TABLE tasks
    ADD COLUMN manually_confirmed_by      UUID,
    ADD COLUMN manual_confirmation_reason VARCHAR(500);
