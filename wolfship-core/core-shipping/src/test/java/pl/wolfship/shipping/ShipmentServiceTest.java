package pl.wolfship.shipping;

import pl.wolfship.common.api.SortValidator;
import pl.wolfship.common.security.Requester;
import pl.wolfship.shipping.api.dto.ShipmentRequest;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.api.mapper.ShipmentMapper;
import pl.wolfship.shipping.application.GeocodingService;
import pl.wolfship.shipping.application.LabelService;
import pl.wolfship.shipping.application.ShipmentPersistenceService;
import pl.wolfship.shipping.application.ShipmentService;
import pl.wolfship.shipping.application.TrackingNumberGenerator;
import pl.wolfship.shipping.application.pricing.ShipmentPriceCalculator;
import pl.wolfship.shipping.application.sla.DeliveryPromiseCalculator;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.shipping.domain.exception.InvalidTrackingNumberException;
import pl.wolfship.shipping.domain.exception.ShipmentAccessDeniedException;
import pl.wolfship.shipping.domain.exception.ShipmentCannotBeCancelledException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentCourierStopRepository;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import pl.wolfship.support.AddressBuilder;
import pl.wolfship.support.GeocodingStubs;
import pl.wolfship.support.Requesters;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static pl.wolfship.support.ShipmentBuilder.TRACKING_NUMBER;
import static pl.wolfship.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ShipmentService")
class ShipmentServiceTest {

    private static final Instant NOW = Instant.parse("2026-09-24T18:00:00Z");
    private static final String LABEL_PATH = "labels/" + TRACKING_NUMBER + ".pdf";
    private static final UUID OWNER_ID = UUID.fromString("5f0c2a4e-8d1b-4c3a-9e7f-2b6d8a1c4e30");
    private static final int WEIGHT_GRAMS = 1_000;
    private static final LocalDate PROMISED_DELIVERY_DATE = LocalDate.of(2026, 9, 28);
    private static final PriceQuote PRICE_QUOTE = new PriceQuote(List.of(), Money.ofPln(new BigDecimal("20.00")));
    private static final String VIEWERS = "pl.wolfship.shipping.ShipmentServiceTest#viewers";

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private GeocodingService geocodingService;
    @Mock private LabelService labelService;
    @Mock private TrackingNumberGenerator trackingNumberGenerator;
    @Mock private ShipmentMapper shipmentMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ShipmentPersistenceService shipmentPersistenceService;
    @Mock private ShipmentPriceCalculator priceCalculator;
    @Mock private DeliveryPromiseCalculator deliveryPromiseCalculator;
    @Mock private ShipmentCourierStopRepository courierStopRepository;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private ShipmentService shipmentService;

    @BeforeEach
    void setUp() {
        shipmentService = new ShipmentService(shipmentRepository, geocodingService, labelService,
                trackingNumberGenerator, shipmentMapper, eventPublisher, shipmentPersistenceService,
                clock, new SortValidator(), Runnable::run, priceCalculator,
                deliveryPromiseCalculator, courierStopRepository);
    }

    static Stream<Named<Requester>> viewers() {
        return Stream.of(
                named("owner", Requesters.owner(OWNER_ID)),
                named("admin", Requesters.admin()));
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
        @DisplayName("owner and admin see the shipment")
        void allowedRequesterSeesShipment(Requester requester) {
            Shipment shipment = storedShipment(ShipmentStatus.CREATED);
            ShipmentResponse response = mock(ShipmentResponse.class);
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
        @DisplayName("owner and admin download the label")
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
            assertThat(captor.getValue()).isEqualTo(new ShipmentCancelledEvent(captor.getValue().eventId(), NOW,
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
            ShipmentRequest request = new ShipmentRequest(null, null, ShipmentSize.M, WEIGHT_GRAMS, ServiceLevel.STANDARD, null);
            DataIntegrityViolationException failure = new DataIntegrityViolationException("duplicate tracking number");
            when(shipmentMapper.toEntity(any())).thenReturn(AddressBuilder.anAddress().build());
            when(priceCalculator.calculate(any(), any(), any(), any())).thenReturn(PRICE_QUOTE);
            when(deliveryPromiseCalculator.promiseFor(any())).thenReturn(PROMISED_DELIVERY_DATE);
            when(trackingNumberGenerator.generate()).thenReturn(new TrackingNumber(TRACKING_NUMBER));
            when(geocodingService.geocode(any())).thenReturn(GeocodingStubs.WARSAW_POINT);
            when(labelService.generateAndUploadLabel(any())).thenReturn(LABEL_PATH);
            when(shipmentPersistenceService.saveAndPublishCreated(any())).thenThrow(failure);

            assertThatThrownBy(() -> shipmentService.createShipment(request, OWNER_ID)).isSameAs(failure);

            verify(labelService).deleteLabel(LABEL_PATH);
        }
    }
}
