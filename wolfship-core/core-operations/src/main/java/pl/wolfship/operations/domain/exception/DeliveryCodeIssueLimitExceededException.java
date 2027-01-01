package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class DeliveryCodeIssueLimitExceededException extends BaseBusinessException {
    public DeliveryCodeIssueLimitExceededException(String trackingNumber) {
        super("Daily limit of delivery codes reached for shipment: " + trackingNumber, HttpStatus.TOO_MANY_REQUESTS);
    }
}
