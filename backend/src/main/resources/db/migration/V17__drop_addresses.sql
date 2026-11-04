ALTER TABLE shipments
    DROP COLUMN sender_address_id,
    DROP COLUMN receiver_address_id;

DROP TABLE addresses;
