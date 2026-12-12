package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidCourierAssignmentException extends BaseBusinessException {
    public InvalidCourierAssignmentException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}
