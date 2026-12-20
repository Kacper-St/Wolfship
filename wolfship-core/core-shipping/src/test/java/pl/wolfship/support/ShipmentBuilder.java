package pl.wolfship.support;

import org.springframework.test.util.ReflectionTestUtils;
import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.model.valueobject.Weight;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class ShipmentBuilder {

    public static final String TRACKING_NUMBER = "WLF-20260924-ABCD1234";

    private static final ShipmentSize DEFAULT_SIZE = ShipmentSize.M;
    private static final Weight DEFAULT_WEIGHT = new Weight(1_000);
    private static final Money DEFAULT_PRICE = Money.ofPln(new BigDecimal("20.00"));
    private static final LocalDate DEFAULT_PROMISED_DELIVERY_DATE = LocalDate.of(2026, 9, 28);

    private UUID id = UUID.randomUUID();
    private UUID senderId = UUID.randomUUID();
    private ShipmentStatus status = ShipmentStatus.CREATED;
    private String labelUrl;
    private int lastTaskSequence;

    private ShipmentBuilder() {
    }

    public static ShipmentBuilder aShipment() {
        return new ShipmentBuilder();
    }

    public ShipmentBuilder withId(UUID id) {
        this.id = id;
        return this;
    }

    public ShipmentBuilder withSenderId(UUID senderId) {
        this.senderId = senderId;
        return this;
    }

    public ShipmentBuilder withStatus(ShipmentStatus status) {
        this.status = status;
        return this;
    }

    public ShipmentBuilder withLabelUrl(String labelUrl) {
        this.labelUrl = labelUrl;
        return this;
    }

    public ShipmentBuilder withLastTaskSequence(int lastTaskSequence) {
        this.lastTaskSequence = lastTaskSequence;
        return this;
    }

    public Shipment build() {
        Shipment shipment = Shipment.newShipment()
                .trackingNumber(new TrackingNumber(TRACKING_NUMBER))
                .senderId(senderId)
                .senderAddress(AddressBuilder.anAddress()
                        .withCity(GeocodingStubs.WARSAW)
                        .withEmail("sender@test.com")
                        .build())
                .receiverAddress(AddressBuilder.anAddress()
                        .withCity(GeocodingStubs.KRAKOW)
                        .build())
                .size(DEFAULT_SIZE)
                .weight(DEFAULT_WEIGHT)
                .serviceLevel(ServiceLevel.STANDARD)
                .price(DEFAULT_PRICE)
                .promisedDeliveryDate(DEFAULT_PROMISED_DELIVERY_DATE)
                .build();
        shipment.attachLabel(labelUrl);
        ReflectionTestUtils.setField(shipment, "id", id);
        ReflectionTestUtils.setField(shipment, "status", status);
        ReflectionTestUtils.setField(shipment, "lastTaskSequence", lastTaskSequence);
        return shipment;
    }
}
