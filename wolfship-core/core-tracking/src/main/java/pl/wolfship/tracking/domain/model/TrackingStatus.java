package pl.wolfship.tracking.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TrackingStatus {
    CREATED("Paczka przyjęta w systemie"),
    PICKED_UP("Paczka odebrana przez kuriera"),
    IN_HUB("Paczka w centrum logistycznym"),
    IN_TRANSIT("Paczka w transporcie między hubami"),
    OUT_FOR_DELIVERY("Kurier jedzie do odbiorcy"),
    DELIVERED("Paczka doręczona"),
    RETURNED_TO_SENDER("Paczka oddana"),
    CANCELLED("Paczka anulowana przez nadawcę"),
    ROUTING_FAILED("Nie udało się wyznaczyć trasy przesyłki"),
    DELAYED("Przesyłka jest opóźniona względem planowanego terminu");

    private final String description;
}
