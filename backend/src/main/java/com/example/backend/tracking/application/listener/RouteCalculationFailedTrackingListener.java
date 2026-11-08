package com.example.backend.tracking.application.listener;

import com.example.backend.routing.application.event.RouteCalculationFailedEvent;
import com.example.backend.tracking.application.TrackingEventCommand;
import com.example.backend.tracking.application.TrackingService;
import com.example.backend.tracking.domain.model.TrackingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculationFailedTrackingListener {

    private final TrackingService trackingService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onRouteCalculationFailed(RouteCalculationFailedEvent event) {
        log.info("Recording ROUTING_FAILED tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.ROUTING_FAILED)
                .description("Nie udało się wyznaczyć trasy przesyłki")
                .build());
    }
}
