package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.exception.LabelGenerationException;
import pl.wolfship.shipping.domain.exception.LabelUnavailableException;
import pl.wolfship.shipping.domain.model.Shipment;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class PdfLabelService implements LabelService {

    private static final String PDF_CONTENT_TYPE = "application/pdf";

    private final S3Client s3Client;

    @Value("${app.s3.bucket}")
    private String bucket;

    @Override
    public String generateAndUploadLabel(Shipment shipment) {
        log.info("Generating label for shipment: {}", shipment.getTrackingNumber());

        try {
            byte[] qrBytes = generateQrCode(shipment.getTrackingNumber().value());
            byte[] pdfBytes = generatePdf(shipment, qrBytes);

            String filePath = "labels/" + shipment.getTrackingNumber() + ".pdf";
            uploadLabel(pdfBytes, filePath);

            log.info("Label uploaded: {}", filePath);
            return filePath;

        } catch (Exception e) {
            log.error("Failed to generate label for shipment: {}",
                    shipment.getTrackingNumber(), e);
            throw new LabelGenerationException(shipment.getTrackingNumber().value());
        }
    }

    @Override
    public InputStream getLabelStream(String filePath) {
        try {
            return s3Client.getObject(request -> request.bucket(bucket).key(filePath));
        } catch (SdkException e) {
            log.error("Failed to get label stream for: {}", filePath, e);
            throw new LabelUnavailableException(e);
        }
    }

    private byte[] generateQrCode(String trackingNumber)
            throws WriterException, IOException {

        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(
                trackingNumber,
                BarcodeFormat.QR_CODE,
                300,
                300
        );

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", out);
        return out.toByteArray();
    }

    private byte[] generatePdf(Shipment shipment, byte[] qrBytes)
            throws Exception {

        ByteArrayOutputStream out = new ByteArrayOutputStream();

        Document document = new Document();
        PdfWriter.getInstance(document, out);
        document.open();

        document.add(new Paragraph("WOLFSHIP — ETYKIETA PRZESYLKI"));
        document.add(new Paragraph(" "));

        document.add(new Paragraph("Nr przesylki: "
                + shipment.getTrackingNumber()));
        document.add(new Paragraph(" "));

        document.add(new Paragraph("NADAWCA:"));
        document.add(new Paragraph(
                shipment.getSenderAddress().fullName()));
        document.add(new Paragraph(shipment.getSenderAddress().streetLine()));
        document.add(new Paragraph(shipment.getSenderAddress().cityLine()));
        document.add(new Paragraph(" "));

        document.add(new Paragraph("ODBIORCA:"));
        document.add(new Paragraph(
                shipment.getReceiverAddress().fullName()));
        document.add(new Paragraph(shipment.getReceiverAddress().streetLine()));
        document.add(new Paragraph(shipment.getReceiverAddress().cityLine()));
        document.add(new Paragraph(" "));

        document.add(new Paragraph("Rozmiar: "
                + shipment.getSize().name()));
        document.add(new Paragraph(" "));

        Image qrImage = Image.getInstance(qrBytes);
        qrImage.scaleToFit(200, 200);
        qrImage.setAlignment(Image.ALIGN_CENTER);
        document.add(qrImage);

        document.close();
        return out.toByteArray();
    }

    @Override
    public void deleteLabel(String filePath) {
        try {
            s3Client.deleteObject(request -> request.bucket(bucket).key(filePath));
            log.info("Label deleted: {}", filePath);
        } catch (SdkException e) {
            log.error("Failed to delete label: {}", filePath, e);
        }
    }

    private void uploadLabel(byte[] pdfBytes, String filePath) {
        s3Client.putObject(
                request -> request.bucket(bucket).key(filePath).contentType(PDF_CONTENT_TYPE),
                RequestBody.fromBytes(pdfBytes));
    }
}