package pl.wolfship.notification.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NotificationType {
    SHIPMENT_CREATED("shipment-created", "Wolfship: paczka przyjęta "),
    SHIPMENT_STATUS_CHANGED("shipment-status-changed", "Wolfship: aktualizacja paczki "),
    SHIPMENT_CANCELLED("shipment-cancelled", "Wolfship: paczka anulowana "),
    SHIPMENT_DELAYED("shipment-delayed", "Wolfship: paczka opóźniona "),
    DELIVERY_CODE("delivery-code", "Wolfship: kod odbioru paczki "),
    DELIVERY_FAILED("delivery-failed", "Wolfship: nieudane doręczenie paczki "),
    RETURN_INITIATED("return-initiated", "Wolfship: zwrot paczki "),
    RETURNED_TO_SENDER("returned-to-sender", "Wolfship: paczka zwrócona ");

    private final String template;
    private final String subjectPrefix;
}
