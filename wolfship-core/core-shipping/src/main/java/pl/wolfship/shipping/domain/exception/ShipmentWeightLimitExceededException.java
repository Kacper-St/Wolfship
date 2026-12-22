package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class ShipmentWeightLimitExceededException extends BaseBusinessException {

    public ShipmentWeightLimitExceededException(String size, int weightGrams, int maxWeightGrams) {
        super("Shipment of size " + size + " cannot weigh " + weightGrams + " g, the limit is " + maxWeightGrams + " g",
                HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
