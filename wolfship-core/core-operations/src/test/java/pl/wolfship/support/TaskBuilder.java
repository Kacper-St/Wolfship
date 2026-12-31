package pl.wolfship.support;

import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;

import java.util.UUID;

public final class TaskBuilder {

    private static final String TRACKING_NUMBER = "WLF-20260924-ABCD1234";

    private UUID shipmentId = UUID.randomUUID();
    private String trackingNumber = TRACKING_NUMBER;
    private Courier courier;
    private TaskType type = TaskType.PICKUP;
    private TaskStatus status = TaskStatus.PENDING;
    private int sequenceOrder = 1;
    private UUID sourceHubId;

    private TaskBuilder() {
    }

    public static TaskBuilder aTask() {
        return new TaskBuilder();
    }

    public TaskBuilder withShipmentId(UUID shipmentId) {
        this.shipmentId = shipmentId;
        return this;
    }

    public TaskBuilder withTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
        return this;
    }

    public TaskBuilder withCourier(Courier courier) {
        this.courier = courier;
        return this;
    }

    public TaskBuilder withType(TaskType type) {
        this.type = type;
        return this;
    }

    public TaskBuilder withStatus(TaskStatus status) {
        this.status = status;
        return this;
    }

    public TaskBuilder withSequenceOrder(int sequenceOrder) {
        this.sequenceOrder = sequenceOrder;
        return this;
    }

    public TaskBuilder withSourceHubId(UUID sourceHubId) {
        this.sourceHubId = sourceHubId;
        return this;
    }

    public Task build() {
        return Task.builder()
                .id(UUID.randomUUID())
                .shipmentId(shipmentId)
                .trackingNumber(trackingNumber)
                .courier(courier)
                .taskType(type)
                .taskStatus(status)
                .sequenceOrder(sequenceOrder)
                .sourceHubId(sourceHubId)
                .recipientEmail("receiver@test.com")
                .build();
    }
}
