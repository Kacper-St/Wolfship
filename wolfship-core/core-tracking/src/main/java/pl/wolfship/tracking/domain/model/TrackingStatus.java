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
    OUT_FOR_DELIVERY("Paczka wydana kurierowi do doręczenia"),
    DELIVERY_CODE_SENT("Kod odbioru został wysłany"),
    DELIVERED("Paczka doręczona"),
    DELIVERY_FAILED("Nieudana próba doręczenia"),
    RETURNING_TO_SENDER("Rozpoczęto zwrot do nadawcy"),
    RETURNED_TO_SENDER("Paczka oddana"),
    CANCELLED("Paczka anulowana przez nadawcę"),
    ROUTING_FAILED("Nie udało się wyznaczyć trasy przesyłki"),
    DELAYED("Przesyłka jest opóźniona względem planowanego terminu");

    private final String description;
}
