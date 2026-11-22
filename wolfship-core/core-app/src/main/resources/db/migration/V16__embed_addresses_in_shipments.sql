ALTER TABLE shipments
    ADD COLUMN sender_full_name VARCHAR(255),
    ADD COLUMN sender_email VARCHAR(255),
    ADD COLUMN sender_phone_number VARCHAR(20),
    ADD COLUMN sender_street VARCHAR(255),
    ADD COLUMN sender_house_number VARCHAR(20),
    ADD COLUMN sender_apartment_number VARCHAR(20),
    ADD COLUMN sender_country VARCHAR(2),
    ADD COLUMN sender_city VARCHAR(100),
    ADD COLUMN sender_zip_code VARCHAR(10),
    ADD COLUMN sender_coordinates geometry(Point, 4326),
    ADD COLUMN receiver_full_name VARCHAR(255),
    ADD COLUMN receiver_email VARCHAR(255),
    ADD COLUMN receiver_phone_number VARCHAR(20),
    ADD COLUMN receiver_street VARCHAR(255),
    ADD COLUMN receiver_house_number VARCHAR(20),
    ADD COLUMN receiver_apartment_number VARCHAR(20),
    ADD COLUMN receiver_country VARCHAR(2),
    ADD COLUMN receiver_city VARCHAR(100),
    ADD COLUMN receiver_zip_code VARCHAR(10),
    ADD COLUMN receiver_coordinates geometry(Point, 4326);

UPDATE shipments
SET sender_full_name = addresses.full_name,
    sender_email = addresses.email,
    sender_phone_number = addresses.phone_number,
    sender_street = addresses.street,
    sender_house_number = addresses.house_number,
    sender_apartment_number = addresses.apartment_number,
    sender_country = addresses.country,
    sender_city = addresses.city,
    sender_zip_code = addresses.zip_code,
    sender_coordinates = addresses.coordinates
FROM addresses
WHERE addresses.id = shipments.sender_address_id;

UPDATE shipments
SET receiver_full_name = addresses.full_name,
    receiver_email = addresses.email,
    receiver_phone_number = addresses.phone_number,
    receiver_street = addresses.street,
    receiver_house_number = addresses.house_number,
    receiver_apartment_number = addresses.apartment_number,
    receiver_country = addresses.country,
    receiver_city = addresses.city,
    receiver_zip_code = addresses.zip_code,
    receiver_coordinates = addresses.coordinates
FROM addresses
WHERE addresses.id = shipments.receiver_address_id;

ALTER TABLE shipments
    ALTER COLUMN sender_full_name SET NOT NULL,
    ALTER COLUMN sender_email SET NOT NULL,
    ALTER COLUMN sender_phone_number SET NOT NULL,
    ALTER COLUMN sender_street SET NOT NULL,
    ALTER COLUMN sender_house_number SET NOT NULL,
    ALTER COLUMN sender_country SET NOT NULL,
    ALTER COLUMN sender_city SET NOT NULL,
    ALTER COLUMN sender_zip_code SET NOT NULL,
    ALTER COLUMN receiver_full_name SET NOT NULL,
    ALTER COLUMN receiver_email SET NOT NULL,
    ALTER COLUMN receiver_phone_number SET NOT NULL,
    ALTER COLUMN receiver_street SET NOT NULL,
    ALTER COLUMN receiver_house_number SET NOT NULL,
    ALTER COLUMN receiver_country SET NOT NULL,
    ALTER COLUMN receiver_city SET NOT NULL,
    ALTER COLUMN receiver_zip_code SET NOT NULL,
    ALTER COLUMN sender_address_id DROP NOT NULL,
    ALTER COLUMN receiver_address_id DROP NOT NULL;
