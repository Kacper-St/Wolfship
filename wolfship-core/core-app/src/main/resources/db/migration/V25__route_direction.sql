ALTER TABLE shipment_routes ADD COLUMN direction VARCHAR(20) NOT NULL DEFAULT 'OUTBOUND';
ALTER TABLE shipment_routes DROP CONSTRAINT shipment_routes_shipment_id_key;
ALTER TABLE shipment_routes ADD CONSTRAINT uq_shipment_routes_direction UNIQUE (shipment_id, direction);
