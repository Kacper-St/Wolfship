package pl.wolfship.support;

import pl.wolfship.events.DeliveryCodeIssuedEvent;
import org.springframework.context.event.EventListener;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class IssuedDeliveryCodes {

    private final Map<String, String> codesByTrackingNumber = new ConcurrentHashMap<>();

    @EventListener
    void remember(DeliveryCodeIssuedEvent event) {
        codesByTrackingNumber.put(event.trackingNumber(), event.code());
    }

    public String latestFor(String trackingNumber) {
        return codesByTrackingNumber.get(trackingNumber);
    }
}
