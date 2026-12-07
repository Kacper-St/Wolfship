package com.example.backend.common;

import com.example.backend.common.config.DataInitializer;
import com.example.backend.operations.domain.model.Courier;
import com.example.backend.operations.domain.model.CourierType;
import com.example.backend.operations.domain.repository.CourierRepository;
import com.example.backend.routing.domain.model.Hub;
import com.example.backend.routing.domain.model.HubConnection;
import com.example.backend.routing.domain.model.Zone;
import com.example.backend.routing.domain.repository.HubConnectionRepository;
import com.example.backend.routing.domain.repository.ZoneRepository;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RoleMappingResource;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DataInitializer")
class DataInitializerTest {

    private static final String PASSWORD = "seed-password";
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String ZONE_COURIER_EMAIL = "courier.1465@wolfship.local";
    private static final String LINE_HAUL_COURIER_EMAIL = "linehaul.waw.krk@wolfship.local";
    private static final RoleRepresentation USER_ROLE = new RoleRepresentation("USER", null, false);
    private static final RoleRepresentation COURIER_ROLE = new RoleRepresentation("COURIER", null, false);

    private final Zone zone = Zone.builder().id(UUID.randomUUID()).name("powiat Warszawa").terytCode("1465").build();
    private final Hub warsaw = Hub.builder().id(UUID.randomUUID()).code("WAW").build();
    private final Hub krakow = Hub.builder().id(UUID.randomUUID()).code("KRK").build();

    @Mock
    private RealmResource realm;

    @Mock
    private UsersResource users;

    @Mock
    private UserResource account;

    @Mock
    private RoleMappingResource roleMappings;

    @Mock
    private RoleScopeResource realmRoles;

    @Mock
    private ZoneRepository zoneRepository;

    @Mock
    private HubConnectionRepository hubConnectionRepository;

    @Mock
    private CourierRepository courierRepository;

    private DataInitializer dataInitializer;

    @BeforeEach
    void setUp() {
        dataInitializer = new DataInitializer(
                realm, zoneRepository, hubConnectionRepository, courierRepository, PASSWORD);
    }

    @Test
    @DisplayName("creates keycloak account with courier role for zone without courier")
    void seedsZoneCourier() {
        when(zoneRepository.findAll()).thenReturn(List.of(zone));
        givenNoAccount(ZONE_COURIER_EMAIL);
        givenAssignableRoles();

        seed();

        UserRepresentation createdUser = createdUser();
        assertThat(createdUser.getEmail()).isEqualTo(ZONE_COURIER_EMAIL);
        assertThat(createdUser.isEnabled()).isTrue();
        assertThat(createdUser.isEmailVerified()).isTrue();
        CredentialRepresentation password = createdUser.getCredentials().getFirst();
        assertThat(password.getValue()).isEqualTo(PASSWORD);
        assertThat(password.isTemporary()).isFalse();
        verify(realmRoles).add(List.of(COURIER_ROLE));

        Courier courier = savedCourier();
        assertThat(courier.getUserId()).isEqualTo(USER_ID);
        assertThat(courier.getCourierType()).isEqualTo(CourierType.ZONE_COURIER);
        assertThat(courier.getZoneId()).isEqualTo(zone.getId());
        assertThat(courier.isActive()).isTrue();
    }

    @Test
    @DisplayName("creates line-haul courier for hub connection without courier")
    void seedsLineHaulCourier() {
        when(hubConnectionRepository.findAllWithHubs()).thenReturn(
                List.of(HubConnection.builder().sourceHub(warsaw).targetHub(krakow).build()));
        givenNoAccount(LINE_HAUL_COURIER_EMAIL);
        givenAssignableRoles();

        seed();

        assertThat(createdUser().getEmail()).isEqualTo(LINE_HAUL_COURIER_EMAIL);
        Courier courier = savedCourier();
        assertThat(courier.getUserId()).isEqualTo(USER_ID);
        assertThat(courier.getCourierType()).isEqualTo(CourierType.LINE_HAUL_COURIER);
        assertThat(courier.getSourceHubId()).isEqualTo(warsaw.getId());
        assertThat(courier.getTargetHubId()).isEqualTo(krakow.getId());
    }

    @Test
    @DisplayName("skips zone that already has courier without calling keycloak")
    void skipsStaffedZone() {
        when(zoneRepository.findAll()).thenReturn(List.of(zone));
        when(courierRepository.findAll()).thenReturn(List.of(Courier.builder().zoneId(zone.getId()).build()));

        seed();

        verifyNoInteractions(realm);
        verify(courierRepository, never()).save(any());
    }

    @Test
    @DisplayName("skips hub connection that already has courier without calling keycloak")
    void skipsStaffedHubConnection() {
        when(hubConnectionRepository.findAllWithHubs()).thenReturn(
                List.of(HubConnection.builder().sourceHub(warsaw).targetHub(krakow).build()));
        when(courierRepository.findAll()).thenReturn(List.of(
                Courier.builder().sourceHubId(warsaw.getId()).targetHubId(krakow.getId()).build()));

        seed();

        verifyNoInteractions(realm);
        verify(courierRepository, never()).save(any());
    }

    @Test
    @DisplayName("reuses existing keycloak account when only courier is missing")
    void reusesExistingAccount() {
        UserRepresentation existingUser = new UserRepresentation();
        existingUser.setId(USER_ID.toString());
        when(zoneRepository.findAll()).thenReturn(List.of(zone));
        when(realm.users()).thenReturn(users);
        when(users.searchByEmail(ZONE_COURIER_EMAIL, true)).thenReturn(List.of(existingUser));
        givenAssignableRoles();

        seed();

        verify(users, never()).create(any());
        assertThat(savedCourier().getUserId()).isEqualTo(USER_ID);
    }

    private void seed() {
        dataInitializer.run(new DefaultApplicationArguments());
    }

    private void givenNoAccount(String email) {
        when(realm.users()).thenReturn(users);
        when(users.searchByEmail(email, true)).thenReturn(List.of());
        when(users.create(any())).thenReturn(Response.created(URI.create("/users/" + USER_ID)).build());
    }

    private void givenAssignableRoles() {
        when(users.get(USER_ID.toString())).thenReturn(account);
        when(account.roles()).thenReturn(roleMappings);
        when(roleMappings.realmLevel()).thenReturn(realmRoles);
        when(realmRoles.listAvailable()).thenReturn(List.of(USER_ROLE, COURIER_ROLE));
    }

    private UserRepresentation createdUser() {
        ArgumentCaptor<UserRepresentation> createdUser = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(users).create(createdUser.capture());
        return createdUser.getValue();
    }

    private Courier savedCourier() {
        ArgumentCaptor<Courier> savedCourier = ArgumentCaptor.forClass(Courier.class);
        verify(courierRepository).save(savedCourier.capture());
        return savedCourier.getValue();
    }
}
