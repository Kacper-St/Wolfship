package pl.wolfship.users.api.mapper;

import pl.wolfship.users.api.dto.UserResponse;
import pl.wolfship.users.api.dto.UserSummaryResponse;
import pl.wolfship.users.domain.model.UserRole;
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
