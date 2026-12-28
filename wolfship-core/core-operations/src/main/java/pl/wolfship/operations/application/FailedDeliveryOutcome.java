package pl.wolfship.operations.application;

/**
 * What happens to a shipment after a failed delivery.
 */
public enum FailedDeliveryOutcome {
    RETRY,
    RETURN_TO_SENDER,
    REQUIRES_INTERVENTION
}
