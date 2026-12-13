package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.model.Shipment;

import java.io.InputStream;

/**
 * Generates shipment labels and keeps them in object storage.
 */
public interface LabelService {
    /**
     * Generates the PDF label with a QR code of the tracking number and uploads it to storage.
     *
     * @param shipment shipment with its tracking number and addresses set
     * @return storage key of the uploaded label
     * @throws pl.wolfship.shipping.domain.exception.LabelGenerationException if generation or upload fails
     */
    String generateAndUploadLabel(Shipment shipment);
    /**
     * Opens a stored label. The caller is responsible for closing the stream.
     *
     * @param filePath storage key returned by {@link #generateAndUploadLabel(Shipment)}
     * @return a stream with the PDF content
     * @throws pl.wolfship.shipping.domain.exception.LabelUnavailableException if the label cannot be read
     */
    InputStream getLabelStream(String filePath);
    /**
     * Deletes a stored label. Used as compensation when the shipment could not be saved;
     * failures are logged and not propagated, so they never hide the original error.
     *
     * @param filePath storage key of the label to delete
     */
    void deleteLabel(String filePath);
}