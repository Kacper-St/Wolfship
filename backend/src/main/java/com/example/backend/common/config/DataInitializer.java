package com.example.backend.common.config;

import com.example.backend.operations.domain.model.Courier;
import com.example.backend.operations.domain.model.CourierType;
import com.example.backend.operations.domain.repository.CourierRepository;
import com.example.backend.routing.domain.model.Hub;
import com.example.backend.routing.domain.model.HubConnection;
import com.example.backend.routing.domain.model.Zone;
import com.example.backend.routing.domain.repository.HubConnectionRepository;
import com.example.backend.routing.domain.repository.ZoneRepository;
import jakarta.ws.rs.core.Response;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
@Profile("dev")
public class DataInitializer implements ApplicationRunner {

    private static final String COURIER_ROLE = "COURIER";
    private static final String EMAIL_DOMAIN = "@wolfship.local";

    private final RealmResource realm;
    private final ZoneRepository zoneRepository;
    private final HubConnectionRepository hubConnectionRepository;
    private final CourierRepository courierRepository;
    private final String courierPassword;

    public DataInitializer(RealmResource realm,
                           ZoneRepository zoneRepository,
                           HubConnectionRepository hubConnectionRepository,
                           CourierRepository courierRepository,
                           @Value("${app.seed.courier-password}") String courierPassword) {
        this.realm = realm;
        this.zoneRepository = zoneRepository;
        this.hubConnectionRepository = hubConnectionRepository;
        this.courierRepository = courierRepository;
        this.courierPassword = courierPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Seeding couriers, the first start creates their keycloak accounts and takes longer");
        List<Courier> existingCouriers = courierRepository.findAll();
        zoneRepository.findAll().stream()
                .filter(zone -> !hasZoneCourier(existingCouriers, zone))
                .forEach(this::seedZoneCourier);
        hubConnectionRepository.findAllWithHubs().stream()
                .filter(connection -> !hasLineHaulCourier(existingCouriers, connection))
                .forEach(this::seedLineHaulCourier);
        log.info("Couriers seeded");
    }

    private boolean hasZoneCourier(List<Courier> couriers, Zone zone) {
        return couriers.stream().anyMatch(courier -> zone.getId().equals(courier.getZoneId()));
    }

    private boolean hasLineHaulCourier(List<Courier> couriers, HubConnection connection) {
        UUID sourceHubId = connection.getSourceHub().getId();
        UUID targetHubId = connection.getTargetHub().getId();
        return couriers.stream().anyMatch(courier -> sourceHubId.equals(courier.getSourceHubId())
                && targetHubId.equals(courier.getTargetHubId()));
    }

    private void seedZoneCourier(Zone zone) {
        UUID userId = ensureCourierAccount("courier." + zone.getTerytCode(), "Kurier", zone.getName());
        courierRepository.save(Courier.builder()
                .userId(userId)
                .courierType(CourierType.ZONE_COURIER)
                .zoneId(zone.getId())
                .build());
    }

    private void seedLineHaulCourier(HubConnection connection) {
        Hub source = connection.getSourceHub();
        Hub target = connection.getTargetHub();
        UUID userId = ensureCourierAccount("linehaul." + source.getCode() + "." + target.getCode(),
                "Przewoźnik", source.getCode() + "-" + target.getCode());
        courierRepository.save(Courier.builder()
                .userId(userId)
                .courierType(CourierType.LINE_HAUL_COURIER)
                .sourceHubId(source.getId())
                .targetHubId(target.getId())
                .build());
    }

    private UUID ensureCourierAccount(String emailLocalPart, String firstName, String lastName) {
        String email = (emailLocalPart + EMAIL_DOMAIN).toLowerCase(Locale.ROOT);
        String userId = realm.users().searchByEmail(email, true).stream()
                .findFirst()
                .map(UserRepresentation::getId)
                .orElseGet(() -> createAccount(email, firstName, lastName));

        assignCourierRole(userId);
        return UUID.fromString(userId);
    }

    private String createAccount(String email, String firstName, String lastName) {
        CredentialRepresentation password = new CredentialRepresentation();
        password.setType(CredentialRepresentation.PASSWORD);
        password.setValue(courierPassword);
        password.setTemporary(false);

        UserRepresentation user = new UserRepresentation();
        user.setUsername(email);
        user.setEmail(email);
        user.setEmailVerified(true);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEnabled(true);
        user.setCredentials(List.of(password));

        try (Response response = realm.users().create(user)) {
            return CreatedResponseUtil.getCreatedId(response);
        }
    }

    private void assignCourierRole(String userId) {
        RoleScopeResource realmRoles = realm.users().get(userId).roles().realmLevel();
        List<RoleRepresentation> missingCourierRole = realmRoles.listAvailable().stream()
                .filter(role -> COURIER_ROLE.equals(role.getName()))
                .toList();
        realmRoles.add(missingCourierRole);
    }
}
