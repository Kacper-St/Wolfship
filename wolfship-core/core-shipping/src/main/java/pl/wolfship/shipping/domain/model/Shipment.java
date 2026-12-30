package pl.wolfship.shipping.domain.model;

import pl.wolfship.shipping.domain.exception.IllegalShipmentStateTransitionException;
import pl.wolfship.shipping.domain.exception.ScanOutOfOrderException;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.model.valueobject.Weight;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.EmbeddedColumnNaming;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "shipments", indexes = {
        @Index(name = "idx_tracking", columnList = "trackingNumber"),
        @Index(name = "idx_sender", columnList = "senderId"),
        @Index(name = "idx_status", columnList = "status")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @Column(unique = true, nullable = false)
    private TrackingNumber trackingNumber;

    @NotNull
    @Column(nullable = false)
    private UUID senderId;

    @NotNull
    @Embedded
    @EmbeddedColumnNaming("sender_%s")
    private Address senderAddress;

    @NotNull
    @Embedded
    @EmbeddedColumnNaming("receiver_%s")
    private Address receiverAddress;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentStatus status;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentSize size;

    @NotNull
    @Embedded
    private Weight weight;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceLevel serviceLevel;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "declared_value"))
    @AttributeOverride(name = "currency", column = @Column(name = "declared_value_currency", length = 3))
    private Money declaredValue;

    @NotNull
    @Embedded
    private Money price;

    @NotNull
    @Column(nullable = false)
    private LocalDate promisedDeliveryDate;

    @Version
    private long version;

    @Column(nullable = false)
    private int lastTaskSequence;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    private String labelUrl;

    private Instant pickedUpAt;

    private Instant deliveredAt;

    private Instant cancelledAt;

    private Instant delayedAt;

    /**
     * Creates a new shipment in status {@code CREATED}, before geocoding and label generation. Called through
     * {@code Shipment.newShipment()...build()}, so every value is named and nothing else can be set.
     *
     * @param trackingNumber  public tracking number
     * @param senderId        identifier of the user who sends the shipment
     * @param senderAddress   sender address without coordinates
     * @param receiverAddress receiver address without coordinates
     * @param size            parcel size
     * @param weight          declared parcel weight, within the limit of the size
     * @param serviceLevel    delivery speed bought by the sender
     * @param declaredValue   declared value for insurance, or {@code null} when none is declared
     * @param price           price charged for the shipment
     * @param promisedDeliveryDate delivery date promised to the sender
     * @throws NullPointerException if a required value is missing
     */
    @Builder(builderMethodName = "newShipment", builderClassName = "NewShipmentBuilder")
    private Shipment(TrackingNumber trackingNumber, UUID senderId, Address senderAddress,
                     Address receiverAddress, ShipmentSize size, Weight weight,
                     ServiceLevel serviceLevel, Money declaredValue, Money price,
                     LocalDate promisedDeliveryDate) {
        this.trackingNumber = Objects.requireNonNull(trackingNumber, "trackingNumber");
        this.senderId = Objects.requireNonNull(senderId, "senderId");
        this.senderAddress = Objects.requireNonNull(senderAddress, "senderAddress");
        this.receiverAddress = Objects.requireNonNull(receiverAddress, "receiverAddress");
        this.size = Objects.requireNonNull(size, "size");
        this.weight = Objects.requireNonNull(weight, "weight");
        this.serviceLevel = Objects.requireNonNull(serviceLevel, "serviceLevel");
        this.declaredValue = declaredValue;
        this.price = Objects.requireNonNull(price, "price");
        this.promisedDeliveryDate = Objects.requireNonNull(promisedDeliveryDate, "promisedDeliveryDate");
        this.status = ShipmentStatus.CREATED;
    }

    /**
     * Records the storage location of the generated PDF label.
     *
     * @param labelUrl key of the label in object storage
     */
    public void attachLabel(String labelUrl) {
        this.labelUrl = labelUrl;
    }

    /**
     * Assigns geocoded coordinates to the sender and receiver addresses.
     *
     * @param senderCoordinates   coordinates of the sender address
     * @param receiverCoordinates coordinates of the receiver address
     */
    public void locate(GeoPoint senderCoordinates, GeoPoint receiverCoordinates) {
        senderAddress = senderAddress.withCoordinates(senderCoordinates);
        receiverAddress = receiverAddress.withCoordinates(receiverCoordinates);
    }

    /**
     * Applies the outcome of a closed courier task: a scan or a failed delivery. The task sequence orders
     * the changes, because scan events can be delivered again or out of order. A repeated or older scan,
     * and any scan of a shipment in a terminal status, is ignored. A scan that skips a task is rejected,
     * so it can be delivered again after the missing scan has been applied.
     *
     * @param taskSequence position of the closed task in the shipment's task chain, starting at 1
     * @param target       status reached by closing the task, or {@code null} when it only moves the task order forward,
     *                     like the intermediate steps of a return
     * @param clock        source of the current time
     * @return {@code true} if the scan was applied, {@code false} if it was ignored
     * @throws ScanOutOfOrderException if an earlier scan of the shipment has not been applied yet
     * @throws IllegalShipmentStateTransitionException if the transition is not allowed from the current status
     */
    public boolean applyScan(int taskSequence, ShipmentStatus target, Clock clock) {
        if (status.isTerminal() || taskSequence <= lastTaskSequence) {
            return false;
        }
        if (taskSequence > lastTaskSequence + 1) {
            throw new ScanOutOfOrderException(trackingNumber.value(), lastTaskSequence + 1, taskSequence);
        }

        if (target != null) {
            changeStatus(target, clock);
        }
        lastTaskSequence = taskSequence;
        return true;
    }

    /**
     * Marks the shipment as delayed after its promised delivery date has passed. The delay is a flag next to
     * the status, so the shipment keeps moving through its route, and it is recorded only once.
     *
     * @param clock source of the current time
     * @return {@code true} if the shipment has just been marked, {@code false} if it was already delayed
     * @throws IllegalStateException if the delivery promise does not apply in the current status
     */
    public boolean markDelayed(Clock clock) {
        if (!status.isSlaTracked()) {
            throw new IllegalStateException(
                    "Shipment " + trackingNumber.value() + " in status " + status + " cannot be delayed");
        }
        if (delayedAt != null) {
            return false;
        }
        delayedAt = Instant.now(clock);
        return true;
    }

    /**
     * Moves the shipment to the target status and records the time of business milestones:
     * pick-up, delivery and cancellation.
     *
     * @param target the requested next status
     * @param clock  source of the current time
     * @throws IllegalShipmentStateTransitionException if the transition is not allowed from the current status
     */
    public void changeStatus(ShipmentStatus target, Clock clock) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalShipmentStateTransitionException(trackingNumber.value(), status, target);
        }

        status = target;

        switch (target) {
            case PICKED_UP -> pickedUpAt = Instant.now(clock);
            case DELIVERED -> deliveredAt = Instant.now(clock);
            case CANCELLED -> cancelledAt = Instant.now(clock);
            default -> {
            }
        }
    }
}
