package com.example.backend.shipping;

import com.example.backend.common.api.SortValidator;
import com.example.backend.common.exception.InvalidSortPropertyException;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static com.example.backend.support.ShipmentBuilder.TRACKING_NUMBER;
import static com.example.backend.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private GeocodingService geocodingService;
    @Mock private LabelService labelService;
    @Mock private TrackingNumberGenerator trackingNumberGenerator;
    @Mock private ShipmentMapper shipmentMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ShipmentPersistenceService shipmentPersistenceService;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final UUID ownerId = UUID.randomUUID();

    private ShipmentServiceImpl shipmentService;

    @BeforeEach
    void setUp() {
        shipmentService = new ShipmentServiceImpl(shipmentRepository, geocodingService, labelService,
                trackingNumberGenerator, shipmentMapper, eventPublisher, shipmentPersistenceService,
                clock, new SortValidator(), Runnable::run);
    }

    private Shipment storedShipment(ShipmentStatus status) {
        Shipment shipment = aShipment().withSenderId(ownerId).withStatus(status).withLabelUrl(LABEL_PATH).build();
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
        @DisplayName("is rejected when viewing shipment")
        void isRejectedWhenViewing() {
            assertRejectedWithoutQuery(() ->
                    shipmentService.getShipmentByTrackingNumber(MALFORMED_NUMBER, Requesters.admin()));
        }

        @Test
        @DisplayName("is rejected when downloading label")
        void isRejectedWhenDownloadingLabel() {
            assertRejectedWithoutQuery(() -> shipmentService.getLabelStream(MALFORMED_NUMBER, Requesters.admin()));
        }

        @Test
        @DisplayName("is rejected when cancelling shipment")
        void isRejectedWhenCancelling() {
            assertRejectedWithoutQuery(() -> shipmentService.cancelShipment(MALFORMED_NUMBER, Requesters.admin()));
        }
    }

    @Nested
    @DisplayName("viewing shipment")
    class Viewing {

        private void viewAs(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);
            ShipmentResponse response = new ShipmentResponse();
            when(shipmentMapper.toResponse(shipment)).thenReturn(response);

            assertThat(shipmentService.getShipmentByTrackingNumber(TRACKING_NUMBER, requester)).isSameAs(response);
        }

        @Test
        @DisplayName("owner sees own shipment")
        void ownerSeesShipment() {
            viewAs(Requesters.owner(ownerId));
        }

        @Test
        @DisplayName("admin sees any shipment")
        void adminSeesShipment() {
            viewAs(Requesters.admin());
        }

        @Test
        @DisplayName("courier sees any shipment")
        void courierSeesShipment() {
            viewAs(Requesters.courier());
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

        private void downloadAs(Requester requester) {
            storedShipment(ShipmentStatus.CREATED);
            InputStream label = new ByteArrayInputStream(new byte[0]);
            when(labelService.getLabelStream(LABEL_PATH)).thenReturn(label);

            assertThat(shipmentService.getLabelStream(TRACKING_NUMBER, requester)).isSameAs(label);
        }

        @Test
        @DisplayName("owner downloads own label")
        void ownerDownloadsLabel() {
            downloadAs(Requesters.owner(ownerId));
        }

        @Test
        @DisplayName("admin downloads any label")
        void adminDownloadsLabel() {
            downloadAs(Requesters.admin());
        }

        @Test
        @DisplayName("courier downloads any label")
        void courierDownloadsLabel() {
            downloadAs(Requesters.courier());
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

        private void assertCancelledBy(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);

            shipmentService.cancelShipment(TRACKING_NUMBER, requester);

            assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CANCELLED);
            assertThat(shipment.getCancelledAt()).isEqualTo(NOW);
            verify(shipmentRepository).save(shipment);

            ArgumentCaptor<ShipmentCancelledEvent> captor = ArgumentCaptor.forClass(ShipmentCancelledEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertThat(captor.getValue()).isEqualTo(new ShipmentCancelledEvent(
                    shipment.getId(), TRACKING_NUMBER, shipment.getReceiverAddress().getEmail()));
        }

        private void assertDenied(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);

            assertThatThrownBy(() -> shipmentService.cancelShipment(TRACKING_NUMBER, requester))
                    .isInstanceOf(ShipmentAccessDeniedException.class);

            assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CREATED);
            verify(shipmentRepository, never()).save(any());
            verifyNoInteractions(eventPublisher);
        }

        @Test
        @DisplayName("owner cancels own shipment and event is published")
        void ownerCancels() {
            assertCancelledBy(Requesters.owner(ownerId));
        }

        @Test
        @DisplayName("admin cancels any shipment and event is published")
        void adminCancels() {
            assertCancelledBy(Requesters.admin());
        }

        @Test
        @DisplayName("courier cannot cancel")
        void courierCannotCancel() {
            assertDenied(Requesters.courier());
        }

        @Test
        @DisplayName("stranger cannot cancel")
        void strangerCannotCancel() {
            assertDenied(Requesters.stranger());
        }

        @Test
        @DisplayName("picked up shipment cannot be cancelled")
        void pickedUpShipmentCannotBeCancelled() {
            Shipment shipment = storedShipment(ShipmentStatus.PICKED_UP);

            assertThatThrownBy(() -> shipmentService.cancelShipment(TRACKING_NUMBER, Requesters.owner(ownerId)))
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
            when(geocodingService.geocode(any(), any(), any(), any(), any())).thenReturn(GeocodingStubs.WARSAW_POINT);
            when(labelService.generateAndUploadLabel(any())).thenReturn(LABEL_PATH);
            when(shipmentPersistenceService.saveAndPublishCreated(any())).thenThrow(failure);

            assertThatThrownBy(() -> shipmentService.createShipment(request, ownerId)).isSameAs(failure);

            verify(labelService).deleteLabel(LABEL_PATH);
        }
    }

    @Nested
    @DisplayName("listing shipments")
    class Listing {

        @Test
        @DisplayName("rejects unknown sort property before querying")
        void rejectsUnknownSortProperty() {
            Pageable pageable = PageRequest.of(0, 20, Sort.by("foo"));

            assertThatThrownBy(() -> shipmentService.getMyShipments(ownerId, pageable))
                    .isInstanceOf(InvalidSortPropertyException.class);

            verifyNoInteractions(shipmentRepository);
        }
    }
}
