package com.example.backend.shipping.integration;

import com.example.backend.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Address migration — integration")
class AddressMigrationIntegrationTest extends IntegrationTest {

    private static final UUID SENDER_ADDRESS_ID = UUID.randomUUID();
    private static final UUID RECEIVER_ADDRESS_ID = UUID.randomUUID();

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    @Transactional
    @DisplayName("moves both addresses into the shipment row and drops the old table")
    void movesAddressesIntoShipment() {
        createOldLayoutInSeparateSchema();
        insertAddress(SENDER_ADDRESS_ID, "Jan Kowalski", "jan@test.com", "111111111", "Prosta", "1", "2A",
                "PL", "Warszawa", "00-001", "POINT(21.0122 52.2297)");
        insertAddress(RECEIVER_ADDRESS_ID, "Anna Schmidt", "anna@test.com", "222222222", "Hauptstrasse", "3", null,
                "DE", "Berlin", "10117", null);
        insertShipment();

        runMigration("V16__embed_addresses_in_shipments.sql");
        runMigration("V17__drop_addresses.sql");

        assertThat(readAddress("sender"))
                .containsEntry("full_name", "Jan Kowalski")
                .containsEntry("email", "jan@test.com")
                .containsEntry("phone_number", "111111111")
                .containsEntry("street", "Prosta")
                .containsEntry("house_number", "1")
                .containsEntry("apartment_number", "2A")
                .containsEntry("country", "PL")
                .containsEntry("city", "Warszawa")
                .containsEntry("zip_code", "00-001")
                .containsEntry("coordinates", "SRID=4326;POINT(21.0122 52.2297)");
        assertThat(readAddress("receiver"))
                .containsEntry("full_name", "Anna Schmidt")
                .containsEntry("email", "anna@test.com")
                .containsEntry("phone_number", "222222222")
                .containsEntry("street", "Hauptstrasse")
                .containsEntry("house_number", "3")
                .containsEntry("apartment_number", null)
                .containsEntry("country", "DE")
                .containsEntry("city", "Berlin")
                .containsEntry("zip_code", "10117")
                .containsEntry("coordinates", null);
        assertThat(jdbcTemplate.queryForObject("SELECT to_regclass('addresses') IS NULL", Boolean.class)).isTrue();
    }

    private void createOldLayoutInSeparateSchema() {
        jdbcTemplate.execute("CREATE SCHEMA address_migration");
        jdbcTemplate.execute("SET LOCAL search_path TO address_migration, public");
        runMigration("V3__address_shipment.sql");
        runMigration("V4__add_coordinates_to_address.sql");
    }

    private void runMigration(String fileName) {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/" + fileName));
            return null;
        });
    }

    private void insertAddress(UUID id, String fullName, String email, String phoneNumber, String street,
                               String houseNumber, String apartmentNumber, String country, String city,
                               String zipCode, String coordinates) {
        jdbcTemplate.update("""
                INSERT INTO addresses (id, full_name, email, phone_number, street, house_number, apartment_number,
                                       country, city, zip_code, coordinates)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_GeomFromText(?, 4326))
                """, id, fullName, email, phoneNumber, street, houseNumber, apartmentNumber,
                country, city, zipCode, coordinates);
    }

    private void insertShipment() {
        jdbcTemplate.update("""
                INSERT INTO shipments (id, tracking_number, sender_id, sender_address_id, receiver_address_id,
                                       status, size, price)
                VALUES (?, 'WLF-20261101-ABCD1234', ?, ?, ?, 'CREATED', 'M', 15.00)
                """, UUID.randomUUID(), UUID.randomUUID(), SENDER_ADDRESS_ID, RECEIVER_ADDRESS_ID);
    }

    private Map<String, Object> readAddress(String party) {
        return jdbcTemplate.queryForMap("""
                SELECT %1$s_full_name AS full_name, %1$s_email AS email, %1$s_phone_number AS phone_number,
                       %1$s_street AS street, %1$s_house_number AS house_number,
                       %1$s_apartment_number AS apartment_number, %1$s_country AS country, %1$s_city AS city,
                       %1$s_zip_code AS zip_code, ST_AsEWKT(%1$s_coordinates) AS coordinates
                FROM shipments
                """.formatted(party));
    }
}
