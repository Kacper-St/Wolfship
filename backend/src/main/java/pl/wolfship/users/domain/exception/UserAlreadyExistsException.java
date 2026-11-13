package pl.wolfship.users.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class UserAlreadyExistsException extends BaseBusinessException {

    public UserAlreadyExistsException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}