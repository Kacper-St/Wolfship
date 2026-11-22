package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.model.Shipment;

import java.io.InputStream;

public interface LabelService {
    String generateAndUploadLabel(Shipment shipment);
    InputStream getLabelStream(String filePath);
    void deleteLabel(String filePath);
}