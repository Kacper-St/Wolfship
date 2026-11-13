package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidZipCodeException extends BaseBusinessException {

    public InvalidZipCodeException(String zipCode) {
        super("Invalid polish zip code: " + zipCode, HttpStatus.BAD_REQUEST);
    }
}
