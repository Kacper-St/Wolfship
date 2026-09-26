package com.example.backend.support;

import com.example.backend.operations.domain.model.Courier;
import com.example.backend.operations.domain.model.CourierType;
import com.example.backend.operations.domain.repository.CourierRepository;
import com.example.backend.routing.domain.repository.ZoneRepository;
import com.example.backend.users.domain.model.Role;
import com.example.backend.users.domain.model.RoleName;
import com.example.backend.users.domain.model.User;
import com.example.backend.users.domain.repository.RoleRepository;
import com.example.backend.users.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Point;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
public class CourierSeeder {

    public static final String COURIER_PASSWORD = "courier-password";

    private final ZoneRepository zoneRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CourierRepository courierRepository;
    private final PasswordEncoder passwordEncoder;

    public String seedZoneCourierAt(Point location) {
        UUID zoneId = zoneRepository.findZoneByCoordinates(location.getX(), location.getY())
                .orElseThrow()
                .getId();

        User user = userRepository.save(courierUser());

        courierRepository.save(Courier.builder()
                .userId(user.getId())
                .courierType(CourierType.ZONE_COURIER)
                .zoneId(zoneId)
                .active(true)
                .build());

        return user.getEmail();
    }

    private User courierUser() {
        Role courierRole = roleRepository.findByName(RoleName.ROLE_COURIER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_COURIER)));

        User user = new User();
        user.setEmail("courier-" + UUID.randomUUID() + "@test.com");
        user.setFirstName("Kurier");
        user.setLastName("Testowy");
        user.setPassword(passwordEncoder.encode(COURIER_PASSWORD));
        user.setActive(true);
        user.setForcePasswordChange(false);
        user.setRoles(Set.of(courierRole));
        return user;
    }
}
