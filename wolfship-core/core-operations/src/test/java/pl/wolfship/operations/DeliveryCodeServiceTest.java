package pl.wolfship.operations;

import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.DeliveryCodeProperties;
import pl.wolfship.operations.application.DeliveryCodeService;
import pl.wolfship.operations.domain.exception.DeliveryCodeIssueLimitExceededException;
import pl.wolfship.operations.domain.exception.InvalidDeliveryCodeException;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.DeliveryCode;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.DeliveryCodeRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeliveryCodeService")
class DeliveryCodeServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);
    private static final String CODE = "048213";
    private static final String CODE_HASH = "hash";
    private static final int MAX_ISSUES_PER_DAY = 3;

    @Mock private DeliveryCodeRepository deliveryCodeRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private CourierService courierService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private BusinessCalendar calendar;
    @Mock private ApplicationEventPublisher eventPublisher;

    private final Courier courier = Courier.builder().id(UUID.randomUUID()).userId(UUID.randomUUID()).build();
    private final Task delivery = Task.builder()
            .id(UUID.randomUUID())
            .shipmentId(UUID.randomUUID())
            .trackingNumber("WLF-20261231-CODE0001")
            .taskType(TaskType.DELIVERY)
            .courier(courier)
            .build();

    private DeliveryCodeService deliveryCodeService;

    @BeforeEach
    void setUp() {
        deliveryCodeService = new DeliveryCodeService(deliveryCodeRepository, taskRepository, courierService,
                passwordEncoder, new DeliveryCodeProperties(MAX_ISSUES_PER_DAY), calendar, eventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC));
        when(calendar.today()).thenReturn(TODAY);
    }

    @Test
    @DisplayName("rejects a code from an earlier day without counting a wrong attempt")
    void rejectsExpiredCode() {
        DeliveryCode code = activeCode(TODAY.minusDays(1));

        assertThatThrownBy(() -> deliveryCodeService.verify(delivery, CODE))
                .isInstanceOf(InvalidDeliveryCodeException.class)
                .hasMessageContaining("expired");

        assertThat(code.getUsedAt()).isNull();
        assertThat(code.getFailedAttempts()).isZero();
    }

    @Test
    @DisplayName("keeps the current code when the daily limit of codes is reached")
    void keepsCurrentCodeWhenDailyLimitIsReached() {
        DeliveryCode code = activeCode(TODAY);
        when(courierService.getCourierByUserId(courier.getUserId())).thenReturn(courier);
        when(taskRepository.findById(delivery.getId())).thenReturn(Optional.of(delivery));
        when(deliveryCodeRepository.countByTaskIdAndValidOn(delivery.getId(), TODAY)).thenReturn(MAX_ISSUES_PER_DAY);

        assertThatThrownBy(() -> deliveryCodeService.reissue(delivery.getId(), courier.getUserId()))
                .isInstanceOf(DeliveryCodeIssueLimitExceededException.class);

        assertThat(code.getRevokedAt()).isNull();
        verifyNoInteractions(eventPublisher);
    }

    private DeliveryCode activeCode(LocalDate validOn) {
        DeliveryCode code = new DeliveryCode(delivery.getId(), CODE_HASH, validOn, NOW);
        when(deliveryCodeRepository.findByTaskIdAndRevokedAtIsNullAndUsedAtIsNull(delivery.getId()))
                .thenReturn(Optional.of(code));
        return code;
    }
}
