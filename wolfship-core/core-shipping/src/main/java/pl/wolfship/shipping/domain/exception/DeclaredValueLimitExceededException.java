package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

public class DeclaredValueLimitExceededException extends BaseBusinessException {

    public DeclaredValueLimitExceededException(BigDecimal declaredValue, BigDecimal maxDeclaredValue) {
        super("Declared value " + declaredValue + " exceeds the limit of " + maxDeclaredValue,
                HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
