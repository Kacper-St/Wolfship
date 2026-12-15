package pl.wolfship.notification.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NotificationType {
    SHIPMENT_CREATED("Wolfship — paczka przyjęta: "),
    SHIPMENT_STATUS_CHANGED("Wolfship — aktualizacja paczki: "),
    SHIPMENT_CANCELLED("Wolfship — paczka anulowana: ");

    private final String subjectPrefix;
}
