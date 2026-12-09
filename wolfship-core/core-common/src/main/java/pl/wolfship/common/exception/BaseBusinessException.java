package pl.wolfship.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base class of domain exceptions that are expected in normal operation. The message is safe to show to clients
 * and the status is returned as is by {@link GlobalExceptionHandler}.
 */
@Getter
public abstract class BaseBusinessException extends RuntimeException {

    private final HttpStatus httpStatus;

    public BaseBusinessException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public BaseBusinessException(String message, HttpStatus httpStatus, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
    }
}
