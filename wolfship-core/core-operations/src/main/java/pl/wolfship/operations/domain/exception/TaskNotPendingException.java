package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class TaskNotPendingException extends BaseBusinessException {
    public TaskNotPendingException(UUID taskId) {
        super("Task is not pending: " + taskId, HttpStatus.CONFLICT);
    }
}
