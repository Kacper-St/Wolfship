package com.example.backend.shipping;

import com.example.backend.common.api.SortValidator;
import com.example.backend.common.security.Requester;
import com.example.backend.shipping.api.dto.ShipmentRequest;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import com.example.backend.shipping.api.mapper.ShipmentMapper;
import com.example.backend.shipping.application.GeocodingService;
import com.example.backend.shipping.application.LabelService;
import com.example.backend.shipping.application.ShipmentPersistenceService;
import com.example.backend.shipping.application.ShipmentServiceImpl;
import com.example.backend.shipping.application.TrackingNumberGenerator;
import com.example.backend.shipping.application.event.ShipmentCancelledEvent;
import com.example.backend.shipping.domain.exception.InvalidTrackingNumberException;
import com.example.backend.shipping.domain.exception.ShipmentAccessDeniedException;
import com.example.backend.shipping.domain.exception.ShipmentCannotBeCancelledException;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import com.example.backend.support.GeocodingStubs;
import com.example.backend.support.Requesters;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static com.example.backend.support.ShipmentBuilder.TRACKING_NUMBER;
import static com.example.backend.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ShipmentServiceImpl")
class ShipmentServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-09-24T18:00:00Z");
    private static final String LABEL_PATH = "labels/" + TRACKING_NUMBER + ".pdf";
    private static final UUID OWNER_ID = UUID.fromString("5f0c2a4e-8d1b-4c3a-9e7f-2b6d8a1c4e30");
    private static final String VIEWERS = "com.example.backend.shipping.ShipmentServiceImplTest#viewers";

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private GeocodingService geocodingService;
    @Mock private LabelService labelService;
    @Mock private TrackingNumberGenerator trackingNumberGenerator;
    @Mock private ShipmentMapper shipmentMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ShipmentPersistenceService shipmentPersistenceService;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private ShipmentServiceImpl shipmentService;

    @BeforeEach
    void setUp() {
        shipmentService = new ShipmentServiceImpl(shipmentRepository, geocodingService, labelService,
                trackingNumberGenerator, shipmentMapper, eventPublisher, shipmentPersistenceService,
                clock, new SortValidator(), Runnable::run);
    }

    static Stream<Named<Requester>> viewers() {
        return Stream.of(
                named("owner", Requesters.owner(OWNER_ID)),
                named("admin", Requesters.admin()),
                named("courier", Requesters.courier()));
    }

    private Shipment storedShipment(ShipmentStatus status) {
        Shipment shipment = aShipment().withSenderId(OWNER_ID).withStatus(status).withLabelUrl(LABEL_PATH).build();
        when(shipmentRepository.findByTrackingNumber(new TrackingNumber(TRACKING_NUMBER))).thenReturn(Optional.of(shipment));
        return shipment;
    }

    @Nested
    @DisplayName("malformed tracking number")
    class MalformedTrackingNumber {

        private static final String MALFORMED_NUMBER = "abc";

        private void assertRejectedWithoutQuery(ThrowingCallable operation) {
            assertThatThrownBy(operation).isInstanceOf(InvalidTrackingNumberException.class);
            verifyNoInteractions(shipmentRepository);
        }

        @Test
        @DisplayName("is rejected by viewing, label download and cancelling without querying")
        void isRejectedWithoutQuery() {
            assertRejectedWithoutQuery(() ->
                    shipmentService.getShipmentByTrackingNumber(MALFORMED_NUMBER, Requesters.admin()));
            assertRejectedWithoutQuery(() -> shipmentService.getLabelStream(MALFORMED_NUMBER, Requesters.admin()));
            assertRejectedWithoutQuery(() -> shipmentService.cancelShipment(MALFORMED_NUMBER, Requesters.admin()));
        }
    }

    @Nested
    @DisplayName("viewing shipment")
    class Viewing {

        @ParameterizedTest
        @MethodSource(VIEWERS)
        @DisplayName("owner, admin and courier see the shipment")
        void allowedRequesterSeesShipment(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);
            ShipmentResponse response = new ShipmentResponse();
            when(shipmentMapper.toResponse(shipment)).thenReturn(response);

            assertThat(shipmentService.getShipmentByTrackingNumber(TRACKING_NUMBER, requester)).isSameAs(response);
        }

        @Test
        @DisplayName("stranger is denied")
        void strangerIsDenied() {
            storedShipment(ShipmentStatus.CREATED);

            assertThatThrownBy(() -> shipmentService.getShipmentByTrackingNumber(TRACKING_NUMBER, Requesters.stranger()))
                    .isInstanceOf(ShipmentAccessDeniedException.class);
            verifyNoInteractions(shipmentMapper);
        }
    }

    @Nested
    @DisplayName("downloading label")
    class DownloadingLabel {

        @ParameterizedTest
        @MethodSource(VIEWERS)
        @DisplayName("owner, admin and courier download the label")
        void allowedRequesterDownloadsLabel(Requester requester) {
            storedShipment(ShipmentStatus.CREATED);
            InputStream label = new ByteArrayInputStream(new byte[0]);
            when(labelService.getLabelStream(LABEL_PATH)).thenReturn(label);

            assertThat(shipmentService.getLabelStream(TRACKING_NUMBER, requester)).isSameAs(label);
        }

        @Test
        @DisplayName("stranger is denied")
        void strangerIsDenied() {
            storedShipment(ShipmentStatus.CREATED);

            assertThatThrownBy(() -> shipmentService.getLabelStream(TRACKING_NUMBER, Requesters.stranger()))
                    .isInstanceOf(ShipmentAccessDeniedException.class);
            verifyNoInteractions(labelService);
        }
    }

    @Nested
    @DisplayName("cancelling shipment")
    class Cancelling {

        static Stream<Named<Requester>> cancellers() {
            return Stream.of(
                    named("owner", Requesters.owner(OWNER_ID)),
                    named("admin", Requesters.admin()));
        }

        static Stream<Named<Requester>> nonCancellers() {
            return Stream.of(
                    named("courier", Requesters.courier()),
                    named("stranger", Requesters.stranger()));
        }

        @ParameterizedTest
        @MethodSource("cancellers")
        @DisplayName("owner and admin cancel the shipment and event is published")
        void cancelsShipment(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);

            shipmentService.cancelShipment(TRACKING_NUMBER, requester);

            assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CANCELLED);
            assertThat(shipment.getCancelledAt()).isEqualTo(NOW);
            verify(shipmentRepository).save(shipment);

            ArgumentCaptor<ShipmentCancelledEvent> captor = ArgumentCaptor.forClass(ShipmentCancelledEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertThat(captor.getValue()).isEqualTo(new ShipmentCancelledEvent(
                    shipment.getId(), TRACKING_NUMBER, shipment.getReceiverAddress().email()));
        }

        @ParameterizedTest
        @MethodSource("nonCancellers")
        @DisplayName("courier and stranger cannot cancel")
        void deniesCancellation(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);

            assertThatThrownBy(() -> shipmentService.cancelShipment(TRACKING_NUMBER, requester))
                    .isInstanceOf(ShipmentAccessDeniedException.class);

            assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CREATED);
            verify(shipmentRepository, never()).save(any());
            verifyNoInteractions(eventPublisher);
        }

        @Test
        @DisplayName("picked up shipment cannot be cancelled")
        void pickedUpShipmentCannotBeCancelled() {
            Shipment shipment = storedShipment(ShipmentStatus.PICKED_UP);

            assertThatThrownBy(() -> shipmentService.cancelShipment(TRACKING_NUMBER, Requesters.owner(OWNER_ID)))
                    .isInstanceOf(ShipmentCannotBeCancelledException.class);

            assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
            verify(shipmentRepository, never()).save(any());
            verifyNoInteractions(eventPublisher);
        }
    }

    @Nested
    @DisplayName("creating shipment")
    class Creating {

        @Test
        @DisplayName("deletes uploaded label and rethrows when saving fails")
        void deletesLabelWhenSavingFails() {
            ShipmentRequest request = new ShipmentRequest();
            DataIntegrityViolationException failure = new DataIntegrityViolationException("duplicate tracking number");
            when(shipmentMapper.toEntity(request)).thenReturn(aShipment().build());
            when(trackingNumberGenerator.generate()).thenReturn(new TrackingNumber(TRACKING_NUMBER));
            when(geocodingService.geocode(any())).thenReturn(GeocodingStubs.WARSAW_POINT);
            when(labelService.generateAndUploadLabel(any())).thenReturn(LABEL_PATH);
            when(shipmentPersistenceService.saveAndPublishCreated(any())).thenThrow(failure);

            assertThatThrownBy(() -> shipmentService.createShipment(request, OWNER_ID)).isSameAs(failure);

            verify(labelService).deleteLabel(LABEL_PATH);
        }
    }
}
