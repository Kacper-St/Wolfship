package pl.wolfship.events;

/**
 * Reason reported by a courier for a failed delivery. Which reasons allow another attempt
 * is a rule of the operations module.
 */
public enum DeliveryFailureReason {
    RECIPIENT_ABSENT,
    ACCESS_IMPOSSIBLE,
    ADDRESS_NOT_FOUND,
    REFUSED
}
