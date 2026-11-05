package com.example.backend.support;

import com.example.backend.operations.domain.model.Courier;
import com.example.backend.operations.domain.model.CourierType;
import com.example.backend.operations.domain.model.Task;
import com.example.backend.operations.domain.model.TaskStatus;
import com.example.backend.operations.domain.repository.CourierRepository;
import com.example.backend.operations.domain.repository.TaskRepository;
import com.example.backend.routing.domain.model.HubConnection;
import com.example.backend.routing.domain.repository.HubConnectionRepository;
import com.example.backend.routing.domain.repository.ZoneRepository;
import com.example.backend.shipping.domain.model.valueobject.GeoPoint;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class UserSeeder {

    public static final String PASSWORD = KeycloakTestRealm.PASSWORD;
    public static final String ADMIN_EMAIL = "admin@test.com";

    private static final String ADMIN_ROLE = "ADMIN";
    private static final String COURIER_ROLE = "COURIER";
    private static final List<GeoPoint> ZONE_POINTS = List.of(GeocodingStubs.WARSAW_POINT, GeocodingStubs.KRAKOW_POINT);

    private final ZoneRepository zoneRepository;
    private final HubConnectionRepository hubConnectionRepository;
    private final CourierRepository courierRepository;
    private final TaskRepository taskRepository;
    private final KeycloakTestRealm keycloak;
    private final TransactionTemplate transactionTemplate;
    private final Set<String> seededEmails = new HashSet<>();

    UserSeeder(ZoneRepository zoneRepository, HubConnectionRepository hubConnectionRepository,
               CourierRepository courierRepository, TaskRepository taskRepository, KeycloakTestRealm keycloak,
               PlatformTransactionManager transactionManager) {
        this.zoneRepository = zoneRepository;
        this.hubConnectionRepository = hubConnectionRepository;
        this.courierRepository = courierRepository;
        this.taskRepository = taskRepository;
        this.keycloak = keycloak;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public void seedAdmin() {
        if (seededEmails.add(ADMIN_EMAIL)) {
            keycloak.createUser(ADMIN_EMAIL, ADMIN_ROLE);
        }
    }

    public void seedCouriers() {
        for (GeoPoint point : ZONE_POINTS) {
            seedZoneCourier(zoneIdAt(point));
        }
        for (HubConnection connection : hubConnectionRepository.findAllWithHubs()) {
            seedLineHaulCourier(connection);
        }
    }

    public String zoneCourierEmail(GeoPoint point) {
        return "courier-zone-" + zoneIdAt(point) + "@test.com";
    }

    public String courierEmailForNextTask(String trackingNumber) {
        UUID courierUserId = transactionTemplate.execute(status -> {
            Task task = taskRepository
                    .findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING)
                    .orElseThrow();
            return task.getCourier().getUserId();
        });
        return keycloak.emailOf(courierUserId);
    }

    private void seedZoneCourier(UUID zoneId) {
        String email = "courier-zone-" + zoneId + "@test.com";
        if (!seededEmails.add(email)) {
            return;
        }
        UUID userId = keycloak.createUser(email, COURIER_ROLE);
        courierRepository.save(Courier.builder()
                .userId(userId)
                .courierType(CourierType.ZONE_COURIER)
                .zoneId(zoneId)
                .active(true)
                .build());
    }

    private void seedLineHaulCourier(HubConnection connection) {
        String email = "line-haul-" + connection.getId() + "@test.com";
        if (!seededEmails.add(email)) {
            return;
        }
        UUID userId = keycloak.createUser(email, COURIER_ROLE);
        courierRepository.save(Courier.builder()
                .userId(userId)
                .courierType(CourierType.LINE_HAUL_COURIER)
                .sourceHubId(connection.getSourceHub().getId())
                .targetHubId(connection.getTargetHub().getId())
                .active(true)
                .build());
    }

    private UUID zoneIdAt(GeoPoint point) {
        return zoneRepository.findZoneByCoordinates(point.longitude(), point.latitude()).orElseThrow().getId();
    }
}
