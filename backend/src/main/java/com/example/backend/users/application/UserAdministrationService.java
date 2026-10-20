package com.example.backend.users.application;

import com.example.backend.common.api.SortValidator;
import com.example.backend.users.api.dto.CreateUserRequest;
import com.example.backend.users.api.dto.UpdateUserRequest;
import com.example.backend.users.api.dto.UserResponse;
import com.example.backend.users.api.dto.UserSummaryResponse;
import com.example.backend.users.api.mapper.UserMapper;
import com.example.backend.users.domain.exception.UserAlreadyExistsException;
import com.example.backend.users.domain.exception.UserNotFoundException;
import com.example.backend.users.domain.model.UserRole;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAdministrationService {

    private static final List<String> ACCOUNT_SETUP_ACTIONS = List.of("UPDATE_PASSWORD", "VERIFY_EMAIL");
    private static final Set<String> SORTABLE_PROPERTIES = Set.of();

    private final RealmResource realm;
    private final UserMapper userMapper;
    private final SortValidator sortValidator;

    public UserResponse createUser(CreateUserRequest request) {
        String userId = createAccount(request);
        UserResource account = realm.users().get(userId);

        replaceRoles(account, request.roles());
        account.executeActionsEmail(ACCOUNT_SETUP_ACTIONS);

        log.info("User {} created with roles {}", userId, request.roles());
        return toResponse(account, account.toRepresentation());
    }

    public Page<UserSummaryResponse> getUsers(Pageable pageable) {
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        List<UserSummaryResponse> users = realm.users()
                .list(Math.toIntExact(pageable.getOffset()), pageable.getPageSize())
                .stream()
                .map(userMapper::toSummaryResponse)
                .toList();

        return new PageImpl<>(users, pageable, realm.users().count());
    }

    public UserResponse getUser(UUID id) {
        UserResource account = accountOf(id);
        return toResponse(account, findRepresentation(account));
    }

    public UserResponse updateUser(UUID id, UpdateUserRequest request) {
        UserResource account = accountOf(id);
        UserRepresentation user = findRepresentation(account);

        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        account.update(user);
        replaceRoles(account, request.roles());

        log.info("User {} updated with roles {}", id, request.roles());
        return toResponse(account, user);
    }

    public void disableUser(UUID id) {
        UserResource account = accountOf(id);
        UserRepresentation user = findRepresentation(account);

        user.setEnabled(false);
        account.update(user);

        log.info("User {} disabled", id);
    }

    private String createAccount(CreateUserRequest request) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(request.email());
        user.setEmail(request.email());
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEnabled(true);

        try (Response response = realm.users().create(user)) {
            if (response.getStatus() == Response.Status.CONFLICT.getStatusCode()) {
                throw new UserAlreadyExistsException("Email already taken");
            }
            return CreatedResponseUtil.getCreatedId(response);
        }
    }

    private UserResource accountOf(UUID id) {
        return realm.users().get(id.toString());
    }

    private UserRepresentation findRepresentation(UserResource account) {
        try {
            return account.toRepresentation();
        } catch (NotFoundException e) {
            throw new UserNotFoundException("User not found");
        }
    }

    private void replaceRoles(UserResource account, Set<UserRole> requestedRoles) {
        RoleScopeResource realmRoles = account.roles().realmLevel();

        Set<UserRole> revokedRoles = EnumSet.complementOf(EnumSet.copyOf(requestedRoles));
        realmRoles.remove(selectRoles(realmRoles.listAll(), revokedRoles));
        realmRoles.add(selectRoles(realmRoles.listAvailable(), requestedRoles));
    }

    private List<RoleRepresentation> selectRoles(List<RoleRepresentation> roles, Set<UserRole> selectedRoles) {
        Set<String> selectedNames = selectedRoles.stream().map(UserRole::name).collect(Collectors.toSet());
        return roles.stream()
                .filter(role -> selectedNames.contains(role.getName()))
                .toList();
    }

    private UserResponse toResponse(UserResource account, UserRepresentation user) {
        List<RoleRepresentation> effectiveRoles = account.roles().realmLevel().listEffective();
        Set<UserRole> roles = selectRoles(effectiveRoles, EnumSet.allOf(UserRole.class)).stream()
                .map(role -> UserRole.valueOf(role.getName()))
                .collect(Collectors.toSet());
        return userMapper.toResponse(user, roles);
    }
}
