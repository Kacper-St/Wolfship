package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class TaskNotFoundException extends BaseBusinessException {
    public TaskNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}