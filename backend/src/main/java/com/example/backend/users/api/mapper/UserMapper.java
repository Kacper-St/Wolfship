package com.example.backend.users.api.mapper;

import com.example.backend.users.api.dto.UserResponse;
import com.example.backend.users.api.dto.UserSummaryResponse;
import com.example.backend.users.domain.model.UserRole;
import org.keycloak.representations.idm.UserRepresentation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Set;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "roles", source = "roles")
    UserResponse toResponse(UserRepresentation user, Set<UserRole> roles);

    UserSummaryResponse toSummaryResponse(UserRepresentation user);
}
