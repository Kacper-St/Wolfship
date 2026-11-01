package com.example.backend.shipping.application;

import com.example.backend.shipping.domain.exception.LabelGenerationException;
import com.example.backend.shipping.domain.model.Shipment;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.MinioException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class LabelServiceImpl implements LabelService {

    private final MinioClient minioClient;

    @Value("${app.minio.bucket-name}")
    private String bucketName;

    @Retryable(
            retryFor = {MinioException.class, IOException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2)
    )

    @Override
    public String generateAndUploadLabel(Shipment shipment) {
        log.info("Generating label for shipment: {}", shipment.getTrackingNumber());

        try {
            byte[] qrBytes = generateQrCode(shipment.getTrackingNumber().value());
            byte[] pdfBytes = generatePdf(shipment, qrBytes);

            String filePath = "labels/" + shipment.getTrackingNumber() + ".pdf";
            uploadToMinio(pdfBytes, filePath);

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
            return minioClient.getObject(
                    io.minio.GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(filePath)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to get label stream for: {}", filePath, e);
            throw new LabelGenerationException(filePath);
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
                shipment.getSenderAddress().getFullName()));
        document.add(new Paragraph(
                shipment.getSenderAddress().getStreet() + " "
                        + shipment.getSenderAddress().getHouseNumber()));
        document.add(new Paragraph(
                shipment.getSenderAddress().getZipCode() + " "
                        + shipment.getSenderAddress().getCity()));
        document.add(new Paragraph(" "));

        document.add(new Paragraph("ODBIORCA:"));
        document.add(new Paragraph(
                shipment.getReceiverAddress().getFullName()));
        document.add(new Paragraph(
                shipment.getReceiverAddress().getStreet() + " "
                        + shipment.getReceiverAddress().getHouseNumber()));
        document.add(new Paragraph(
                shipment.getReceiverAddress().getZipCode() + " "
                        + shipment.getReceiverAddress().getCity()));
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
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucketName)
                    .object(filePath)
                    .build());
            log.info("Label deleted: {}", filePath);
        } catch (Exception e) {
            log.error("Failed to delete label: {}", filePath, e);
        }
    }

    private void uploadToMinio(byte[] pdfBytes, String fileName)
            throws Exception {

        minioClient.putObject(
                PutObjectArgs.builder()
                        .bucket(bucketName)
                        .object(fileName)
                        .stream(new ByteArrayInputStream(pdfBytes),
                                pdfBytes.length, -1)
                        .contentType("application/pdf")
                        .build()
        );
    }

    @Recover
    public String recoverGenerateAndUploadLabel(Exception e, Shipment shipment) {
        log.error("Label generation failed permanently after 3 attempts for: {}", shipment.getTrackingNumber(), e);
        throw new LabelGenerationException(shipment.getTrackingNumber().value());
    }
}