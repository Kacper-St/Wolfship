package com.example.backend.support;

import com.example.backend.operations.domain.model.Courier;
import com.example.backend.operations.domain.model.Task;
import com.example.backend.operations.domain.model.TaskStatus;
import com.example.backend.operations.domain.model.TaskType;

import java.util.UUID;

public final class TaskBuilder {

    private UUID shipmentId = UUID.randomUUID();
    private String trackingNumber = ShipmentBuilder.TRACKING_NUMBER;
    private Courier courier;
    private TaskType type = TaskType.PICKUP;
    private TaskStatus status = TaskStatus.PENDING;
    private int sequenceOrder = 1;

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

    public Task build() {
        return Task.builder()
                .id(UUID.randomUUID())
                .shipmentId(shipmentId)
                .trackingNumber(trackingNumber)
                .courier(courier)
                .taskType(type)
                .taskStatus(status)
                .sequenceOrder(sequenceOrder)
                .receiverEmail("receiver@test.com")
                .build();
    }
}
