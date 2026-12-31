package pl.wolfship.operations;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.operations.application.DeliveryProperties;
import pl.wolfship.operations.application.DeliveryRetryPolicy;
import pl.wolfship.operations.application.FailedDeliveryOutcome;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DeliveryRetryPolicy")
class DeliveryRetryPolicyTest {

    private static final int MAX_ATTEMPTS = 3;

    private final DeliveryRetryPolicy retryPolicy = new DeliveryRetryPolicy(new DeliveryProperties(MAX_ATTEMPTS));

    @ParameterizedTest(name = "{0}, {1}, attempt {2} -> {3}")
    @CsvSource({
            "OUTBOUND, RECIPIENT_ABSENT, 2, RETRY",
            "OUTBOUND, RECIPIENT_ABSENT, 3, RETURN_TO_SENDER",
            "OUTBOUND, REFUSED, 1, RETURN_TO_SENDER",
            "RETURN, RECIPIENT_ABSENT, 3, REQUIRES_INTERVENTION"
    })
    @DisplayName("retries temporary obstacles up to the limit, then depends on the direction")
    void decidesWhatHappensAfterFailure(RouteDirection direction, DeliveryFailureReason reason, int attemptNumber,
                                        FailedDeliveryOutcome expected) {
        assertThat(retryPolicy.decide(direction, reason, attemptNumber)).isEqualTo(expected);
    }
}
