CREATE TABLE shipment_courier_stops (
    id              UUID PRIMARY KEY,
    shipment_id     UUID NOT NULL,
    courier_user_id UUID NOT NULL,
    stop_address    VARCHAR(20) NOT NULL,
    assigned_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_shipment_courier_stops UNIQUE (shipment_id, courier_user_id, stop_address)
);
