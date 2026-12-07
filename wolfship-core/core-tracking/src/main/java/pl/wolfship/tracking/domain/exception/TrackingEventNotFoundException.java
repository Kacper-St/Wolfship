package pl.wolfship.tracking.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class TrackingEventNotFoundException extends BaseBusinessException {
    public TrackingEventNotFoundException(String trackingNumber) {
        super("No tracking events found for: " + trackingNumber, HttpStatus.NOT_FOUND);
    }
}