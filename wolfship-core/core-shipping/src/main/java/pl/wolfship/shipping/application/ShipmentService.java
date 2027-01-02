package pl.wolfship.shipping.application;

import pl.wolfship.common.api.SortValidator;
import pl.wolfship.common.security.Requester;
import pl.wolfship.shipping.api.dto.CourierStopResponse;
import pl.wolfship.shipping.api.dto.ShipmentRequest;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.api.mapper.ShipmentMapper;
import pl.wolfship.shipping.application.pricing.ShipmentPriceCalculator;
import pl.wolfship.shipping.application.sla.DeliveryPromiseCalculator;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.shipping.domain.exception.LabelGenerationException;
import pl.wolfship.shipping.domain.exception.LabelUnavailableException;
import pl.wolfship.shipping.domain.exception.ShipmentAccessDeniedException;
import pl.wolfship.shipping.domain.exception.ShipmentCannotBeCancelledException;
import pl.wolfship.shipping.domain.exception.ShipmentNotFoundException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;
import pl.wolfship.shipping.domain.model.valueobject.Weight;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentCourierStopRepository;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Entry point of the shipment lifecycle on the sender side: creating, reading and cancelling shipments.
 * Status changes caused by couriers arrive asynchronously through events and are handled by listeners,
 * not by this service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentService {

    private static final Set<String> SORTABLE_PROPERTIES = Set.of(
            "createdAt", "updatedAt", "status", "trackingNumber", "promisedDeliveryDate");

    private final ShipmentRepository shipmentRepository;
    private final GeocodingService geocodingService;
    private final LabelService labelService;
    private final TrackingNumberGenerator trackingNumberGenerator;
    private final ShipmentMapper shipmentMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final ShipmentPersistenceService shipmentPersistenceService;
    private final Clock clock;
    private final SortValidator sortValidator;
    private final Executor applicationTaskExecutor;
    private final ShipmentPriceCalculator priceCalculator;
    private final DeliveryPromiseCalculator deliveryPromiseCalculator;
    private final ShipmentCourierStopRepository courierStopRepository;

    /**
     * Creates a shipment: prices it, promises a delivery date, geocodes both addresses in parallel, generates and uploads the PDF label,
     * then stores the shipment and publishes {@link pl.wolfship.events.ShipmentCreatedEvent} in one transaction.
     * The method itself is not transactional, so no database connection is held during external calls.
     * If storing fails, the already uploaded label is deleted to avoid orphaned files.
     *
     * @param request  validated shipment data from the sender
     * @param senderId identifier of the authenticated sender
     * @return the created shipment with its tracking number and status {@code CREATED}
     * @throws pl.wolfship.shipping.domain.exception.InvalidAddressException if an address cannot be geocoded
     * @throws pl.wolfship.shipping.domain.exception.GeocodingException if the geocoding service is unavailable
     * @throws LabelGenerationException if the label cannot be generated or uploaded
     * @throws pl.wolfship.shipping.domain.exception.ShipmentWeightLimitExceededException if the weight exceeds the size limit
     * @throws pl.wolfship.shipping.domain.exception.DeclaredValueLimitExceededException if the declared value is too high
     */
    public ShipmentResponse createShipment(ShipmentRequest request, UUID senderId) {
        log.info("Creating shipment for sender: {}", senderId);

        Shipment shipment = buildShipment(request, senderId);
        geocodeAddresses(shipment);

        String labelUrl = labelService.generateAndUploadLabel(shipment);
        shipment.attachLabel(labelUrl);

        Shipment saved = saveOrDeleteLabel(shipment, labelUrl);

        log.info("Shipment created successfully: {}", saved.getTrackingNumber());
        return shipmentMapper.toResponse(saved);
    }

    /**
     * Returns a shipment visible to the requester: its sender or an administrator. Couriers read only
     * their own stops, through {@link #getCourierStops(String, Requester)}.
     *
     * @param trackingNumber public tracking number of the shipment
     * @param requester      authenticated user asking for the shipment
     * @return the shipment details
     * @throws ShipmentNotFoundException if no shipment has this tracking number
     * @throws ShipmentAccessDeniedException if the requester may not view the shipment
     */
    @Transactional(readOnly = true)
    public ShipmentResponse getShipmentByTrackingNumber(String trackingNumber, Requester requester) {
        log.info("Getting shipment by tracking number: {}", trackingNumber);

        Shipment shipment = findShipment(trackingNumber);
        assertCanView(shipment, requester);

        return shipmentMapper.toResponse(shipment);
    }

    /**
     * Returns one page of shipments created by the given sender.
     *
     * @param senderId identifier of the authenticated sender
     * @param pageable requested page; sorting is limited to {@code createdAt}, {@code updatedAt}, {@code status}
     *                 and {@code trackingNumber}
     * @return the requested page of the sender's shipments
     * @throws pl.wolfship.common.exception.InvalidSortPropertyException if sorting uses an unsupported property
     */
    @Transactional(readOnly = true)
    public Page<ShipmentResponse> getMyShipments(UUID senderId, Pageable pageable) {
        log.info("Getting shipments for sender: {}, page: {}", senderId, pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        Page<Shipment> shipments = shipmentRepository.findAllBySenderId(senderId, pageable);

        return shipments.map(shipmentMapper::toResponse);
    }

    /**
     * Returns one page of shipments for which no route could be calculated, so an administrator can resolve them.
     *
     * @param pageable requested page, with the same sorting limits as {@link #getMyShipments(UUID, Pageable)}
     * @return the requested page of shipments in status {@code ROUTING_FAILED}
     * @throws pl.wolfship.common.exception.InvalidSortPropertyException if sorting uses an unsupported property
     */
    @Transactional(readOnly = true)
    public Page<ShipmentResponse> getRoutingFailures(Pageable pageable) {
        log.info("Getting shipments with failed routing, page: {}", pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        return shipmentRepository.findAllByStatus(ShipmentStatus.ROUTING_FAILED, pageable)
                .map(shipmentMapper::toResponse);
    }

    /**
     * Returns one page of active shipments that missed their promised delivery date, so an administrator can
     * follow them up. Delivered and cancelled shipments drop out of the list.
     *
     * @param pageable requested page, with the same sorting limits as {@link #getMyShipments(UUID, Pageable)}
     *                 plus {@code promisedDeliveryDate}
     * @return the requested page of delayed shipments
     * @throws pl.wolfship.common.exception.InvalidSortPropertyException if sorting uses an unsupported property
     */
    @Transactional(readOnly = true)
    public Page<ShipmentResponse> getDelayedShipments(Pageable pageable) {
        log.info("Getting delayed shipments, page: {}", pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        return shipmentRepository.findAllByDelayedAtIsNotNullAndStatusIn(ShipmentStatus.slaTrackedStatuses(), pageable)
                .map(shipmentMapper::toResponse);
    }

    /**
     * Cancels a shipment on behalf of its sender or an administrator and publishes
     * {@link ShipmentCancelledEvent}, which cancels pending courier tasks and notifies the receiver after commit.
     * Only shipments that have not been picked up yet can be cancelled.
     *
     * @param trackingNumber public tracking number of the shipment
     * @param requester      authenticated user cancelling the shipment
     * @throws ShipmentNotFoundException if no shipment has this tracking number
     * @throws ShipmentAccessDeniedException if the requester is neither the sender nor an administrator
     * @throws ShipmentCannotBeCancelledException if the current status does not allow cancellation
     */
    @Transactional
    public void cancelShipment(String trackingNumber, Requester requester) {
        log.info("Cancelling shipment: {} by: {}", trackingNumber, requester.id());

        Shipment shipment = findShipment(trackingNumber);
        assertCanCancel(shipment, requester);

        if (!shipment.getStatus().canTransitionTo(ShipmentStatus.CANCELLED)) {
            throw new ShipmentCannotBeCancelledException(
                    shipment.getTrackingNumber().value(),
                    shipment.getStatus().name()
            );
        }

        shipment.changeStatus(ShipmentStatus.CANCELLED, clock);
        shipmentRepository.save(shipment);

        eventPublisher.publishEvent(new ShipmentCancelledEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                shipment.getId(),
                shipment.getTrackingNumber().value(),
                shipment.getReceiverAddress().email()
        ));

        log.info("Shipment {} cancelled successfully", trackingNumber);
    }

    /**
     * Opens the stored PDF label of a shipment, with the same access rules as
     * {@link #getShipmentByTrackingNumber(String, Requester)}. The caller is responsible for closing the stream.
     *
     * @param trackingNumber public tracking number of the shipment
     * @param requester      authenticated user asking for the label
     * @return a stream with the PDF content
     * @throws ShipmentNotFoundException if no shipment has this tracking number
     * @throws ShipmentAccessDeniedException if the requester may not view the shipment
     * @throws LabelUnavailableException if the label cannot be read from storage
     */
    @Transactional(readOnly = true)
    public InputStream getLabelStream(String trackingNumber, Requester requester) {
        Shipment shipment = findShipment(trackingNumber);
        assertCanView(shipment, requester);
        return labelService.getLabelStream(shipment.getLabelUrl());
    }

    /**
     * Returns the addresses the courier has to visit for a shipment. Only stops of the courier's own tasks are
     * returned, and only while the shipment status still requires the visit.
     *
     * @param trackingNumber public tracking number of the shipment
     * @param requester      authenticated courier
     * @return stops of this courier, never empty
     * @throws ShipmentNotFoundException if no shipment has this tracking number
     * @throws ShipmentAccessDeniedException if the courier has no stop to visit now
     */
    @Transactional(readOnly = true)
    public List<CourierStopResponse> getCourierStops(String trackingNumber, Requester requester) {
        Shipment shipment = findShipment(trackingNumber);

        List<CourierStopResponse> stops = courierStopRepository
                .findAllByShipmentIdAndCourierUserId(shipment.getId(), requester.id())
                .stream()
                .filter(stop -> shipment.getStatus().exposesStop(stop.getStopAddress()))
                .map(stop -> shipmentMapper.toStopResponse(shipment, stop))
                .toList();
        if (stops.isEmpty()) {
            throw new ShipmentAccessDeniedException(trackingNumber);
        }
        return stops;
    }

    private Shipment findShipment(String trackingNumber) {
        return shipmentRepository.findByTrackingNumber(new TrackingNumber(trackingNumber))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + trackingNumber));
    }

    private void assertCanView(Shipment shipment, Requester requester) {
        boolean canView = isOwner(shipment, requester) || requester.isAdmin();
        if (!canView) {
            throw new ShipmentAccessDeniedException(shipment.getTrackingNumber().value());
        }
    }

    private void assertCanCancel(Shipment shipment, Requester requester) {
        boolean canCancel = isOwner(shipment, requester) || requester.isAdmin();
        if (!canCancel) {
            throw new ShipmentAccessDeniedException(shipment.getTrackingNumber().value());
        }
    }

    private boolean isOwner(Shipment shipment, Requester requester) {
        return shipment.getSenderId().equals(requester.id());
    }

    private Shipment saveOrDeleteLabel(Shipment shipment, String labelUrl) {
        try {
            return shipmentPersistenceService.saveAndPublishCreated(shipment);
        } catch (RuntimeException e) {
            log.error("Saving shipment {} failed, deleting its label", shipment.getTrackingNumber());
            labelService.deleteLabel(labelUrl);
            throw e;
        }
    }

    private Shipment buildShipment(ShipmentRequest request, UUID senderId) {
        Weight weight = new Weight(request.weightGrams());
        PriceQuote quote = priceCalculator.calculate(
                request.size(), weight, request.serviceLevel(), request.declaredValue());
        Money declaredValue = request.declaredValue() == null ? null : Money.ofPln(request.declaredValue());

        return Shipment.newShipment()
                .trackingNumber(trackingNumberGenerator.generate())
                .senderId(senderId)
                .senderAddress(shipmentMapper.toEntity(request.senderAddress()))
                .receiverAddress(shipmentMapper.toEntity(request.receiverAddress()))
                .size(request.size())
                .weight(weight)
                .serviceLevel(request.serviceLevel())
                .declaredValue(declaredValue)
                .price(quote.total())
                .promisedDeliveryDate(deliveryPromiseCalculator.promiseFor(request.serviceLevel()))
                .build();
    }

    private void geocodeAddresses(Shipment shipment) {
        CompletableFuture<GeoPoint> senderCoordinates = geocodeAsync(shipment.getSenderAddress());
        CompletableFuture<GeoPoint> receiverCoordinates = geocodeAsync(shipment.getReceiverAddress());

        shipment.locate(senderCoordinates.join(), receiverCoordinates.join());
    }

    private CompletableFuture<GeoPoint> geocodeAsync(Address address) {
        return CompletableFuture.supplyAsync(() -> geocodingService.geocode(address), applicationTaskExecutor);
    }
}
