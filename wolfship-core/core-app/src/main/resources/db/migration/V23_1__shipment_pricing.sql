ALTER TABLE shipments
    ADD COLUMN weight_grams            INTEGER,
    ADD COLUMN service_level           VARCHAR(20),
    ADD COLUMN declared_value          DECIMAL(19, 2),
    ADD COLUMN declared_value_currency VARCHAR(3);

UPDATE shipments SET
    weight_grams = CASE size WHEN 'S' THEN 5000 WHEN 'M' THEN 10000 WHEN 'L' THEN 20000 ELSE 30000 END,
    service_level = 'STANDARD';

ALTER TABLE shipments
    ALTER COLUMN weight_grams SET NOT NULL,
    ALTER COLUMN service_level SET NOT NULL,
    ADD CONSTRAINT chk_shipments_weight CHECK (weight_grams > 0),
    ADD CONSTRAINT chk_shipments_declared_value
        CHECK ((declared_value IS NULL) = (declared_value_currency IS NULL));
