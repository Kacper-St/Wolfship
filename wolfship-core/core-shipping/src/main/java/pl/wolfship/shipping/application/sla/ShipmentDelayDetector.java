package pl.wolfship.shipping.application.sla;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ShipmentDelayDetector {

    private final ShipmentDelayService shipmentDelayService;

    @Scheduled(cron = "${app.sla.delay-check-cron}", zone = "${app.business-time.zone}")
    void markOverdueShipments() {
        shipmentDelayService.markOverdueShipments();
    }
}
