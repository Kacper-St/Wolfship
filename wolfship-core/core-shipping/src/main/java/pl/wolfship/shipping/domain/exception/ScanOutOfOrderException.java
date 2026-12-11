package pl.wolfship.shipping.domain.exception;

public class ScanOutOfOrderException extends RuntimeException {

    public ScanOutOfOrderException(String trackingNumber, int expectedTaskSequence, int actualTaskSequence) {
        super("Shipment " + trackingNumber + " expects scan of task " + expectedTaskSequence
                + " but received task " + actualTaskSequence);
    }
}
