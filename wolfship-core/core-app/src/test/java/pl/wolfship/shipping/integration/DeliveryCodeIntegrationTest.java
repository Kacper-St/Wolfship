package pl.wolfship.shipping.integration;

import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.IssuedDeliveryCodes;
import pl.wolfship.support.ShipmentScanner;
import pl.wolfship.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Delivery code and manual confirmation — end to end")
class DeliveryCodeIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final String REASON = "Odbiorca nie dostał kodu";

    @Autowired private UserSeeder userSeeder;
    @Autowired private ShipmentScanner scanner;
    @Autowired private IssuedDeliveryCodes issuedDeliveryCodes;
    @Autowired private TaskRepository taskRepository;

    private String senderToken;
    private String trackingNumber;
    private String courierToken;
    private Task delivery;

    @BeforeEach
    void bringShipmentOutForDelivery() {
        userSeeder.seedAdmin();
        userSeeder.seedCouriers();
        senderToken = api.register("sender-" + UUID.randomUUID() + "@test.com");
        trackingNumber = api.createShipment(senderToken, WARSAW, KRAKOW).getBody().trackingNumber();
        await().atMost(ASYNC_TIMEOUT).ignoreExceptions().until(() -> scanner.nextTask(trackingNumber) != null);
        scanner.scanUntil(api, TaskType.DELIVERY, trackingNumber);
        delivery = scanner.nextTask(trackingNumber);
        courierToken = scanner.nextCourierToken(api, trackingNumber);
    }

    @Test
    @DisplayName("wrong codes lock the delivery until the courier requests a new code")
    void wrongCodesLockDeliveryUntilNewCode() {
        String lockedCode = issuedDeliveryCodes.latestFor(trackingNumber);

        assertThat(api.scan(courierToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        for (int attempt = 0; attempt < MAX_FAILED_ATTEMPTS; attempt++) {
            assertThat(scanDelivery(differentFrom(lockedCode))).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        assertThat(scanDelivery(lockedCode)).isEqualTo(HttpStatus.LOCKED);

        assertThat(api.reissueDeliveryCode(courierToken, delivery.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(scanDelivery(issuedDeliveryCodes.latestFor(trackingNumber))).isEqualTo(HttpStatus.OK);

        awaitDelivered();
    }

    @Test
    @DisplayName("only an administrator confirms a delivery without the code, which stays visible in the history")
    void administratorConfirmsDeliveryWithoutCode() {
        String adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);

        assertThat(api.confirmDelivery(courierToken, delivery.getId(), REASON).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(api.confirmDelivery(adminToken, delivery.getId(), REASON).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        awaitDelivered();
        assertThat(taskRepository.findById(delivery.getId())).hasValueSatisfying(confirmed -> {
            assertThat(confirmed.getManuallyConfirmedBy()).isNotNull();
            assertThat(confirmed.getManualConfirmationReason()).isEqualTo(REASON);
        });
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            List<String> newestFirst = JsonPath.read(
                    api.trackingHistory(trackingNumber).getBody(), "$[*].description");
            assertThat(newestFirst).startsWith(
                    "Doręczenie potwierdzone przez administratora",
                    "Kod odbioru został wysłany",
                    "Paczka wydana kurierowi do doręczenia");
        });
    }

    private HttpStatusCode scanDelivery(String deliveryCode) {
        return api.scanDelivery(courierToken, trackingNumber, deliveryCode).getStatusCode();
    }

    private String differentFrom(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private void awaitDelivered() {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(api.getShipment(senderToken, trackingNumber).getBody().status())
                        .isEqualTo(ShipmentStatus.DELIVERED));
    }
}
