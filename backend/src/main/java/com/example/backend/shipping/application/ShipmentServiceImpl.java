package com.example.backend.shipping.application;

import com.example.backend.common.api.SortValidator;
import com.example.backend.common.security.Requester;
import com.example.backend.shipping.api.dto.ShipmentRequest;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import com.example.backend.shipping.api.mapper.ShipmentMapper;
import com.example.backend.shipping.application.event.ShipmentCancelledEvent;
import com.example.backend.shipping.application.event.ShipmentCreatedEvent;
import com.example.backend.shipping.domain.exception.LabelGenerationException;
import com.example.backend.shipping.domain.exception.ShipmentAccessDeniedException;
import com.example.backend.shipping.domain.exception.ShipmentCannotBeCancelledException;
import com.example.backend.shipping.domain.exception.ShipmentNotFoundException;
import com.example.backend.shipping.domain.model.Address;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Point;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentServiceImpl implements ShipmentService {

    private static final Set<String> SORTABLE_PROPERTIES = Set.of("createdAt", "updatedAt", "status", "trackingNumber");

    private final ShipmentRepository shipmentRepository;
    private final GeocodingService geocodingService;
    private final LabelService labelService;
    private final TrackingNumberGenerator trackingNumberGenerator;
    private final ShipmentMapper shipmentMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final ShipmentPersistenceService shipmentPersistenceService;
    private final Clock clock;
    private final SortValidator sortValidator;

    @Override
    @Transactional
    public ShipmentResponse createShipment(ShipmentRequest request, UUID senderId) {
        log.info("Creating shipment for sender: {}", senderId);

        Shipment shipment = buildShipment(request, senderId);
        geocodeAddresses(shipment);

        String labelUrl = labelService.generateAndUploadLabel(shipment);
        shipment.setLabelUrl(labelUrl);

        Shipment saved = shipmentPersistenceService.save(shipment);

        publishShipmentCreatedEvent(saved);

        log.info("Shipment created successfully: {}", saved.getTrackingNumber());
        return shipmentMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ShipmentResponse getShipmentByTrackingNumber(String trackingNumber, Requester requester) {
        log.info("Getting shipment by tracking number: {}", trackingNumber);

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ShipmentNotFoundException(
                        "Shipment not found: " + trackingNumber));
        assertCanView(shipment, requester);

        return shipmentMapper.toResponse(shipment);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShipmentResponse> getMyShipments(UUID senderId, Pageable pageable) {
        log.info("Getting shipments for sender: {}, page: {}", senderId, pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        Page<Shipment> shipments = shipmentRepository.findAllBySenderId(senderId, pageable);

        return shipments.map(shipmentMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShipmentResponse> getRoutingFailures(Pageable pageable) {
        log.info("Getting shipments with failed routing, page: {}", pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        return shipmentRepository.findAllByStatus(ShipmentStatus.ROUTING_FAILED, pageable)
                .map(shipmentMapper::toResponse);
    }

    @Override
    @Transactional
    public void cancelShipment(String trackingNumber, Requester requester) {
        log.info("Cancelling shipment: {} by: {}", trackingNumber, requester.id());

        Shipment shipment = shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ShipmentNotFoundException(
                        "Shipment not found: " + trackingNumber));
        assertCanCancel(shipment, requester);

        if (!shipment.getStatus().canTransitionTo(ShipmentStatus.CANCELLED)) {
            throw new ShipmentCannotBeCancelledException(
                    shipment.getTrackingNumber(),
                    shipment.getStatus().name()
            );
        }

        shipment.changeStatus(ShipmentStatus.CANCELLED, clock);
        shipmentRepository.save(shipment);

        eventPublisher.publishEvent(new ShipmentCancelledEvent(
                shipment.getId(),
                shipment.getTrackingNumber(),
                shipment.getReceiverAddress().getEmail()
        ));

        log.info("Shipment {} cancelled successfully", trackingNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public InputStream getLabelStream(String trackingNumber, Requester requester) {
        Shipment shipment = shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ShipmentNotFoundException(
                        "Shipment not found: " + trackingNumber));
        assertCanView(shipment, requester);
        try {
            return labelService.getLabelStream(shipment.getLabelUrl());
        } catch (Exception e) {
            log.error("Failed to get label stream for: {}", trackingNumber, e);
            throw new LabelGenerationException(trackingNumber);
        }
    }

    private void assertCanView(Shipment shipment, Requester requester) {
        boolean canView = isOwner(shipment, requester) || requester.isAdmin() || requester.isCourier();
        if (!canView) {
            throw new ShipmentAccessDeniedException(shipment.getTrackingNumber());
        }
    }

    private void assertCanCancel(Shipment shipment, Requester requester) {
        boolean canCancel = isOwner(shipment, requester) || requester.isAdmin();
        if (!canCancel) {
            throw new ShipmentAccessDeniedException(shipment.getTrackingNumber());
        }
    }

    private boolean isOwner(Shipment shipment, Requester requester) {
        return shipment.getSenderId().equals(requester.id());
    }

    private Shipment buildShipment(ShipmentRequest request, UUID senderId) {
        Shipment shipment = shipmentMapper.toEntity(request);
        shipment.setSenderId(senderId);
        shipment.setTrackingNumber(trackingNumberGenerator.generate());
        return shipment;
    }

    private void geocodeAddresses(Shipment shipment) {
        Address sender = shipment.getSenderAddress();
        Address receiver = shipment.getReceiverAddress();

        CompletableFuture<Point> senderFuture = CompletableFuture.supplyAsync(
                () -> geocodingService.geocode(
                        sender.getStreet(),
                        sender.getHouseNumber(),
                        sender.getCity(),
                        sender.getZipCode(),
                        sender.getCountry()
                ));

        CompletableFuture<Point> receiverFuture = CompletableFuture.supplyAsync(
                () -> geocodingService.geocode(
                        receiver.getStreet(),
                        receiver.getHouseNumber(),
                        receiver.getCity(),
                        receiver.getZipCode(),
                        receiver.getCountry()
                ));

        sender.setCoordinates(senderFuture.join());
        receiver.setCoordinates(receiverFuture.join());
    }

    private void publishShipmentCreatedEvent(Shipment shipment) {
        Point senderPoint = shipment.getSenderAddress().getCoordinates();
        Point receiverPoint = shipment.getReceiverAddress().getCoordinates();

        eventPublisher.publishEvent(new ShipmentCreatedEvent(
                shipment.getId(),
                shipment.getTrackingNumber(),
                shipment.getSenderId(),
                shipment.getReceiverAddress().getEmail(),
                receiverPoint.getY(),
                receiverPoint.getX(),
                senderPoint.getY(),
                senderPoint.getX(),
                shipment.getLabelUrl()
        ));
    }
}