package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class TaskNotCompletedException extends BaseBusinessException {
    public TaskNotCompletedException(String trackingNumber, String previousTaskType) {
        super("Previous task of shipment " + trackingNumber + " is not completed: " + previousTaskType, HttpStatus.CONFLICT);
    }
}