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
import com.example.backend.users.domain.model.Role;
import com.example.backend.users.domain.model.RoleName;
import com.example.backend.users.domain.model.User;
import com.example.backend.users.domain.repository.RoleRepository;
import com.example.backend.users.domain.repository.UserRepository;
import org.locationtech.jts.geom.Point;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class UserSeeder {

    public static final String PASSWORD = "seeded-password";
    public static final String ADMIN_EMAIL = "admin@test.com";

    private static final List<Point> ZONE_POINTS = List.of(GeocodingStubs.WARSAW_POINT, GeocodingStubs.KRAKOW_POINT);

    private final ZoneRepository zoneRepository;
    private final HubConnectionRepository hubConnectionRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CourierRepository courierRepository;
    private final TaskRepository taskRepository;
    private final TransactionTemplate transactionTemplate;
    private final String encodedPassword;

    UserSeeder(ZoneRepository zoneRepository, HubConnectionRepository hubConnectionRepository,
               RoleRepository roleRepository, UserRepository userRepository, CourierRepository courierRepository,
               TaskRepository taskRepository, PlatformTransactionManager transactionManager,
               PasswordEncoder passwordEncoder) {
        this.zoneRepository = zoneRepository;
        this.hubConnectionRepository = hubConnectionRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.courierRepository = courierRepository;
        this.taskRepository = taskRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.encodedPassword = passwordEncoder.encode(PASSWORD);
    }

    public void seedAdmin() {
        if (!userRepository.existsByEmail(ADMIN_EMAIL)) {
            userRepository.save(user(ADMIN_EMAIL, RoleName.ROLE_ADMIN));
        }
    }

    public void seedCouriers() {
        for (Point point : ZONE_POINTS) {
            seedZoneCourier(zoneIdAt(point));
        }
        for (HubConnection connection : hubConnectionRepository.findAllWithHubs()) {
            seedLineHaulCourier(connection);
        }
    }

    public String zoneCourierEmail(Point point) {
        return "courier-zone-" + zoneIdAt(point) + "@test.com";
    }

    public String courierEmailForNextTask(String trackingNumber) {
        return transactionTemplate.execute(status -> {
            Task task = taskRepository
                    .findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING)
                    .orElseThrow();
            return userRepository.findById(task.getCourier().getUserId()).orElseThrow().getEmail();
        });
    }

    private void seedZoneCourier(UUID zoneId) {
        String email = "courier-zone-" + zoneId + "@test.com";
        if (userRepository.existsByEmail(email)) {
            return;
        }
        User user = userRepository.save(user(email, RoleName.ROLE_COURIER));
        courierRepository.save(Courier.builder()
                .userId(user.getId())
                .courierType(CourierType.ZONE_COURIER)
                .zoneId(zoneId)
                .active(true)
                .build());
    }

    private void seedLineHaulCourier(HubConnection connection) {
        String email = "line-haul-" + connection.getId() + "@test.com";
        if (userRepository.existsByEmail(email)) {
            return;
        }
        User user = userRepository.save(user(email, RoleName.ROLE_COURIER));
        courierRepository.save(Courier.builder()
                .userId(user.getId())
                .courierType(CourierType.LINE_HAUL_COURIER)
                .sourceHubId(connection.getSourceHub().getId())
                .targetHubId(connection.getTargetHub().getId())
                .active(true)
                .build());
    }

    private UUID zoneIdAt(Point point) {
        return zoneRepository.findZoneByCoordinates(point.getX(), point.getY()).orElseThrow().getId();
    }

    private User user(String email, RoleName roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(new Role(roleName)));

        User user = new User();
        user.setEmail(email);
        user.setFirstName("Jan");
        user.setLastName("Testowy");
        user.setPassword(encodedPassword);
        user.setActive(true);
        user.setForcePasswordChange(false);
        user.setRoles(Set.of(role));
        return user;
    }
}
