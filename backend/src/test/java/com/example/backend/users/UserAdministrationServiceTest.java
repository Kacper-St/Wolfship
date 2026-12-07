package com.example.backend.users;

import com.example.backend.common.api.SortValidator;
import com.example.backend.common.exception.InvalidSortPropertyException;
import com.example.backend.users.api.dto.CreateUserRequest;
import com.example.backend.users.api.dto.UpdateUserRequest;
import com.example.backend.users.api.dto.UserResponse;
import com.example.backend.users.api.dto.UserSummaryResponse;
import com.example.backend.users.api.mapper.UserMapper;
import com.example.backend.users.application.UserAdministrationService;
import com.example.backend.users.domain.exception.UserAlreadyExistsException;
import com.example.backend.users.domain.exception.UserNotFoundException;
import com.example.backend.users.domain.model.UserRole;
import jakarta.ws.rs.NotFoundException;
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
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserAdministrationService")
class UserAdministrationServiceTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String EMAIL = "courier@test.com";
    private static final RoleRepresentation USER_ROLE = role("USER");
    private static final RoleRepresentation COURIER_ROLE = role("COURIER");
    private static final RoleRepresentation ADMIN_ROLE = role("ADMIN");
    private static final RoleRepresentation DEFAULT_ROLES = role("default-roles-wolfship");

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

    private UserAdministrationService userAdministrationService;

    @BeforeEach
    void setUp() {
        userAdministrationService = new UserAdministrationService(
                realm, Mappers.getMapper(UserMapper.class), new SortValidator());
    }

    @Test
    @DisplayName("creates account, assigns roles and then sends account setup mail")
    void createsAccountWithRolesBeforeSendingMail() {
        givenAccount();
        givenRealmRoles();
        when(users.create(any())).thenReturn(Response.created(URI.create("/users/" + USER_ID)).build());
        when(account.toRepresentation()).thenReturn(user());
        when(realmRoles.listAll()).thenReturn(List.of(DEFAULT_ROLES));
        when(realmRoles.listAvailable()).thenReturn(List.of(USER_ROLE, COURIER_ROLE, ADMIN_ROLE));
        when(realmRoles.listEffective()).thenReturn(List.of(DEFAULT_ROLES, USER_ROLE, COURIER_ROLE));

        UserResponse response = userAdministrationService.createUser(
                new CreateUserRequest(EMAIL, "Jan", "Kowalski", Set.of(UserRole.COURIER)));

        ArgumentCaptor<UserRepresentation> createdUser = ArgumentCaptor.forClass(UserRepresentation.class);
        InOrder inOrder = inOrder(users, realmRoles, account);
        inOrder.verify(users).create(createdUser.capture());
        inOrder.verify(realmRoles).add(List.of(COURIER_ROLE));
        inOrder.verify(account).executeActionsEmail(List.of("UPDATE_PASSWORD", "VERIFY_EMAIL"));
        assertThat(createdUser.getValue().getUsername()).isEqualTo(EMAIL);
        assertThat(createdUser.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(createdUser.getValue().isEnabled()).isTrue();
        assertThat(response).isEqualTo(new UserResponse(
                USER_ID, EMAIL, "Jan", "Kowalski", true, Set.of(UserRole.USER, UserRole.COURIER)));
    }

    @Test
    @DisplayName("rejects account with email already taken in keycloak")
    void rejectsTakenEmail() {
        when(realm.users()).thenReturn(users);
        when(users.create(any())).thenReturn(Response.status(Response.Status.CONFLICT).build());
        CreateUserRequest request = new CreateUserRequest(EMAIL, "Jan", "Kowalski", Set.of(UserRole.COURIER));

        assertThatThrownBy(() -> userAdministrationService.createUser(request))
                .isInstanceOf(UserAlreadyExistsException.class);

        verify(users, never()).get(anyString());
    }

    @Test
    @DisplayName("reports unknown user as not found")
    void reportsUnknownUser() {
        givenAccount();
        when(account.toRepresentation()).thenThrow(new NotFoundException());

        assertThatThrownBy(() -> userAdministrationService.getUser(USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("update replaces business roles and keeps realm default roles")
    void updateReplacesOnlyBusinessRoles() {
        givenAccount();
        givenRealmRoles();
        when(account.toRepresentation()).thenReturn(user());
        when(realmRoles.listAll()).thenReturn(List.of(DEFAULT_ROLES, COURIER_ROLE));
        when(realmRoles.listAvailable()).thenReturn(List.of(USER_ROLE, ADMIN_ROLE));
        when(realmRoles.listEffective()).thenReturn(List.of(DEFAULT_ROLES, USER_ROLE, ADMIN_ROLE));

        UserResponse response = userAdministrationService.updateUser(
                USER_ID, new UpdateUserRequest("Anna", "Nowak", Set.of(UserRole.ADMIN)));

        verify(realmRoles).remove(List.of(COURIER_ROLE));
        verify(realmRoles).add(List.of(ADMIN_ROLE));
        assertThat(response).isEqualTo(new UserResponse(
                USER_ID, EMAIL, "Anna", "Nowak", true, Set.of(UserRole.USER, UserRole.ADMIN)));
    }

    @Test
    @DisplayName("disables account instead of removing it")
    void disablesAccount() {
        givenAccount();
        when(account.toRepresentation()).thenReturn(user());

        userAdministrationService.disableUser(USER_ID);

        ArgumentCaptor<UserRepresentation> updatedUser = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(account).update(updatedUser.capture());
        assertThat(updatedUser.getValue().isEnabled()).isFalse();
        verify(account, never()).remove();
    }

    @Test
    @DisplayName("translates page request to keycloak offset and limit")
    void translatesPageRequest() {
        when(realm.users()).thenReturn(users);
        when(users.list(20, 10)).thenReturn(List.of(user()));
        when(users.count()).thenReturn(21);

        Page<UserSummaryResponse> page = userAdministrationService.getUsers(PageRequest.of(2, 10));

        assertThat(page.getTotalElements()).isEqualTo(21);
        assertThat(page.getContent())
                .containsExactly(new UserSummaryResponse(USER_ID, EMAIL, "Jan", "Kowalski", true));
    }

    @Test
    @DisplayName("rejects sorting that keycloak does not support")
    void rejectsSorting() {
        Pageable sortedByEmail = PageRequest.of(0, 10, Sort.by("email"));

        assertThatThrownBy(() -> userAdministrationService.getUsers(sortedByEmail))
                .isInstanceOf(InvalidSortPropertyException.class);

        verifyNoInteractions(realm);
    }

    private void givenAccount() {
        when(realm.users()).thenReturn(users);
        when(users.get(USER_ID.toString())).thenReturn(account);
    }

    private void givenRealmRoles() {
        when(account.roles()).thenReturn(roleMappings);
        when(roleMappings.realmLevel()).thenReturn(realmRoles);
    }

    private static UserRepresentation user() {
        UserRepresentation user = new UserRepresentation();
        user.setId(USER_ID.toString());
        user.setEmail(EMAIL);
        user.setFirstName("Jan");
        user.setLastName("Kowalski");
        user.setEnabled(true);
        return user;
    }

    private static RoleRepresentation role(String name) {
        return new RoleRepresentation(name, null, false);
    }
}
