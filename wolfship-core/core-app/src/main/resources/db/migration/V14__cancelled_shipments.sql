CREATE TABLE cancelled_shipments (
    shipment_id  UUID PRIMARY KEY,
    cancelled_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
