package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class FailedAttemptNotAllowedException extends BaseBusinessException {
    public FailedAttemptNotAllowedException(UUID taskId) {
        super("Failed attempt can be reported only for a pending delivery task: " + taskId,
                HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
