package pl.wolfship.operations.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.events.RouteDirection;

@Component
@RequiredArgsConstructor
public class DeliveryRetryPolicy {

    private final DeliveryProperties properties;

    /**
     * Decides what happens after a failed delivery. Another attempt makes sense only for a temporary obstacle
     * and while the limit of attempts is not reached. Without it a shipment on its way to the receiver goes back
     * to the sender, and a shipment already being returned needs a decision of an administrator.
     *
     * @param direction     direction in which the shipment was travelling
     * @param reason        reason of the failure
     * @param attemptNumber number of the attempt that has just failed, starting at 1
     * @return what happens to the shipment next
     */
    public FailedDeliveryOutcome decide(RouteDirection direction, DeliveryFailureReason reason, int attemptNumber) {
        if (isTemporary(reason) && attemptNumber < properties.maxAttempts()) {
            return FailedDeliveryOutcome.RETRY;
        }
        return switch (direction) {
            case OUTBOUND -> FailedDeliveryOutcome.RETURN_TO_SENDER;
            case RETURN -> FailedDeliveryOutcome.REQUIRES_INTERVENTION;
        };
    }

    private boolean isTemporary(DeliveryFailureReason reason) {
        return switch (reason) {
            case RECIPIENT_ABSENT, ACCESS_IMPOSSIBLE -> true;
            case ADDRESS_NOT_FOUND, REFUSED -> false;
        };
    }
}
