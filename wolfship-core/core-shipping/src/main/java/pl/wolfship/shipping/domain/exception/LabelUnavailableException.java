package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class LabelUnavailableException extends BaseBusinessException {

    public LabelUnavailableException(Throwable cause) {
        super("Label is temporarily unavailable", HttpStatus.SERVICE_UNAVAILABLE, cause);
    }
}
