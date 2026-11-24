package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class LabelGenerationException extends BaseBusinessException {

    public LabelGenerationException(String trackingNumber) {
        super("Failed to generate label for shipment: " + trackingNumber,
                HttpStatus.INTERNAL_SERVER_ERROR);
    }
}