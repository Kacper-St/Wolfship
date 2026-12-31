package pl.wolfship.tracking.application;

import pl.wolfship.events.RouteDirection;
import pl.wolfship.tracking.api.dto.TrackingEventResponse;
import pl.wolfship.tracking.api.mapper.TrackingMapper;
import pl.wolfship.tracking.domain.exception.TrackingEventNotFoundException;
import pl.wolfship.tracking.domain.model.TrackingEvent;
import pl.wolfship.tracking.domain.repository.TrackingEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Keeps the public, append-only tracking history of shipments. Entries are written by event listeners
 * of this module and never updated.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingService {

    private static final String RETURN_PREFIX = "Zwrot do nadawcy: ";

    private final TrackingEventRepository trackingEventRepository;
    private final TrackingMapper trackingMapper;

    /**
     * Appends an entry to the tracking history of a shipment. An entry from an already recorded source event
     * is skipped, because the event can be delivered more than once.
     *
     * @param command validated entry data
     */
    @Transactional
    public void recordEvent(TrackingEventCommand command) {
        if (trackingEventRepository.existsBySourceEventId(command.sourceEventId())) {
            log.debug("Tracking event {} already recorded, skipping repeated event", command.sourceEventId());
            return;
        }

        log.info("Recording tracking event for shipment: {} status: {}", command.trackingNumber(), command.status());

        TrackingEvent event = TrackingEvent.builder()
                .sourceEventId(command.sourceEventId())
                .occurredAt(command.occurredAt())
                .shipmentId(command.shipmentId())
                .trackingNumber(command.trackingNumber())
                .status(command.status())
                .description(describe(command))
                .hubId(command.hubId())
                .location(command.location())
                .build();

        trackingEventRepository.save(event);

        log.info("Tracking event recorded successfully for: {}", command.trackingNumber());
    }

    /**
     * Returns the tracking history of a shipment, ordered by the moment each event happened, newest first,
     * so a late-recorded entry still lands in its place. The endpoint using it is public,
     * so the response contains only data meant for the receiver.
     *
     * @param trackingNumber public tracking number of the shipment
     * @return history entries, newest event first
     * @throws TrackingEventNotFoundException if the shipment has no history
     */
    @Transactional(readOnly = true)
    public List<TrackingEventResponse> getHistory(String trackingNumber) {
        log.info("Getting tracking history for: {}", trackingNumber);

        List<TrackingEvent> events = trackingEventRepository.findAllByTrackingNumberOrderByOccurredAtDesc(trackingNumber);

        if (events.isEmpty()) {
            throw new TrackingEventNotFoundException(trackingNumber);
        }

        return events.stream()
                .map(trackingMapper::toResponse)
                .toList();
    }

    private String describe(TrackingEventCommand command) {
        String description = command.description() != null
                ? command.description()
                : command.status().getDescription();
        return command.direction() == RouteDirection.RETURN ? RETURN_PREFIX + description : description;
    }
}