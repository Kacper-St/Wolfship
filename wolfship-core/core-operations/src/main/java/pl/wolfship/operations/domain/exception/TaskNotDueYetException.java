package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;

public class TaskNotDueYetException extends BaseBusinessException {
    public TaskNotDueYetException(String trackingNumber, LocalDate scheduledFor) {
        super("Task of shipment " + trackingNumber + " is scheduled for " + scheduledFor, HttpStatus.CONFLICT);
    }
}
