package com.team9.appointment.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import org.springframework.stereotype.Service;

@Service
public class PdfReceiptService {

    public byte[] generateReceiptPdf(AppointmentResponseDto appt) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Color brandBlue = new Color(10, 118, 216);
            Color darkSlate = new Color(15, 23, 42);
            Color mutedGray = new Color(100, 116, 139);
            Color lightBg = new Color(248, 250, 252);
            Color successGreen = new Color(22, 101, 52);

            Font headerTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.WHITE);
            Font headerSubFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(219, 234, 254));
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, brandBlue);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, mutedGray);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, darkSlate);
            Font bigTokenFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, successGreen);

            // Top Banner Table
            PdfPTable banner = new PdfPTable(1);
            banner.setWidthPercentage(100);
            PdfPCell bannerCell = new PdfPCell();
            bannerCell.setBackgroundColor(brandBlue);
            bannerCell.setPadding(16);
            bannerCell.setBorder(Rectangle.NO_BORDER);
            bannerCell.addElement(new Paragraph("QueueFlow - Smart Appointment & Queue Management", headerTitleFont));
            bannerCell.addElement(new Paragraph("Official Digital Appointment Receipt & QR Check-In Pass", headerSubFont));
            banner.addCell(bannerCell);
            banner.setSpacingAfter(16);
            doc.add(banner);

            // Highlight Reference & Token Row
            PdfPTable topStats = new PdfPTable(3);
            topStats.setWidthPercentage(100);
            topStats.setSpacingAfter(14);
            addStatBox(topStats, "BOOKING REFERENCE", safe(appt.getBookingReference()), lightBg, labelFont,
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, darkSlate));
            addStatBox(topStats, "QUEUE TOKEN",
                    appt.getTokenCode() != null ? appt.getTokenCode() : "#" + appt.getTokenNumber(),
                    lightBg, labelFont, bigTokenFont);
            addStatBox(topStats, "STATUS / PRIORITY",
                    safe(appt.getStatus() != null ? appt.getStatus().name() : "BOOKED")
                            + " (" + safe(appt.getQueuePriority() != null ? appt.getQueuePriority().name() : "NORMAL") + ")",
                    lightBg, labelFont,
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, brandBlue));
            doc.add(topStats);

            // Appointment & QR Split Layout
            PdfPTable split = new PdfPTable(new float[]{2.2f, 1.1f});
            split.setWidthPercentage(100);
            split.setSpacingAfter(16);

            PdfPCell detailsCell = new PdfPCell();
            detailsCell.setBorderColor(new Color(226, 232, 240));
            detailsCell.setPadding(12);

            Paragraph secHeading = new Paragraph("APPOINTMENT & SCHEDULE DETAILS", sectionFont);
            secHeading.setSpacingAfter(8);
            detailsCell.addElement(secHeading);

            PdfPTable infoTable = new PdfPTable(new float[]{1.2f, 2.0f});
            infoTable.setWidthPercentage(100);
            addInfoRow(infoTable, "Appointment ID", "#" + appt.getId(), labelFont, valueFont);
            addInfoRow(infoTable, "Customer Name", safe(appt.getCustomerName()), labelFont, valueFont);
            addInfoRow(infoTable, "Customer Email", safe(appt.getCustomerEmail()), labelFont, valueFont);
            addInfoRow(infoTable, "Provider", safe(appt.getProviderName())
                    + (appt.getSpecialization() != null ? " (" + appt.getSpecialization() + ")" : ""),
                    labelFont, valueFont);
            addInfoRow(infoTable, "Department", safe(appt.getDepartmentOrCategory()), labelFont, valueFont);
            addInfoRow(infoTable, "Branch / Location",
                    appt.getBranchName() != null
                            ? appt.getBranchName() + (appt.getBranchAddress() != null ? " (" + appt.getBranchAddress() + ")" : "")
                            : (appt.getClinicOrLocation() != null && !appt.getClinicOrLocation().isBlank()
                                    ? appt.getClinicOrLocation()
                                    : "Main Center"),
                    labelFont, valueFont);
            addInfoRow(infoTable, "Date", appt.getSlotDate() != null ? appt.getSlotDate().toString() : "-", labelFont, valueFont);
            addInfoRow(infoTable, "Time Slot",
                    (appt.getStartTime() != null ? appt.getStartTime().toString() : "")
                            + " - "
                            + (appt.getEndTime() != null ? appt.getEndTime().toString() : ""),
                    labelFont, valueFont);
            if (appt.getServiceName() != null && !appt.getServiceName().isBlank()) {
                addInfoRow(infoTable, "Selected Service",
                        appt.getServiceName() + (appt.getServiceDurationMinutes() != null ? " (" + appt.getServiceDurationMinutes() + " min)" : ""),
                        labelFont, valueFont);
            }
            addInfoRow(infoTable, "Reason / Notes",
                    appt.getReason() != null && !appt.getReason().isBlank() ? appt.getReason() : "General Consultation",
                    labelFont, valueFont);
            if (appt.getPromoCode() != null && !appt.getPromoCode().isBlank()) {
                addInfoRow(infoTable, "Promo Discount",
                        appt.getPromoCode() + (appt.getDiscountAmount() != null ? " (-INR " + appt.getDiscountAmount() + ")" : ""),
                        labelFont, valueFont);
            }
            java.math.BigDecimal displayFee = appt.getQuotedFee() != null ? appt.getQuotedFee() : appt.getConsultationFee();
            String feeLabel = displayFee != null ? "INR " + displayFee : "INR 500.00";
            String payLabel = appt.getPaymentStatus() != null && appt.getPaymentStatus().name().equals("SUCCESS")
                    ? "PAID (" + (appt.getPaidAmount() != null ? "INR " + appt.getPaidAmount() : feeLabel) + ")"
                    : (appt.getPaymentStatus() != null ? appt.getPaymentStatus().name() + " (Fee: " + feeLabel + ")" : "UNPAID (Fee: " + feeLabel + ")");
            addInfoRow(infoTable, "Payment Details", payLabel, labelFont, valueFont);
            if (appt.getCompletionNotes() != null && !appt.getCompletionNotes().isBlank()) {
                addInfoRow(infoTable, "Visit Summary", appt.getCompletionNotes(), labelFont, valueFont);
            }
            if (appt.getFollowUpSuggestedDays() != null) {
                addInfoRow(infoTable, "Follow-Up", "Recommended in " + appt.getFollowUpSuggestedDays() + " days", labelFont, valueFont);
            }
            if (appt.getRefundNote() != null && !appt.getRefundNote().isBlank()) {
                addInfoRow(infoTable, "Refund Policy", appt.getRefundNote(), labelFont, valueFont);
            }

            detailsCell.addElement(infoTable);
            split.addCell(detailsCell);

            // QR Code Cell
            PdfPCell qrCell = new PdfPCell();
            qrCell.setBorderColor(new Color(226, 232, 240));
            qrCell.setBackgroundColor(lightBg);
            qrCell.setPadding(12);
            qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

            Paragraph qrLabel = new Paragraph("SCAN FOR CHECK-IN", sectionFont);
            qrLabel.setAlignment(Element.ALIGN_CENTER);
            qrLabel.setSpacingAfter(8);
            qrCell.addElement(qrLabel);

            String qrPayload = appt.getQrCodePayload() != null
                    ? appt.getQrCodePayload()
                    : (appt.getQrToken() != null ? "T9QR:" + appt.getQrToken() : "T9REF:" + appt.getBookingReference());
            Image qrImage = buildQrImage(qrPayload, 145);
            qrImage.setAlignment(Element.ALIGN_CENTER);
            qrCell.addElement(qrImage);

            Paragraph qrHint = new Paragraph("Present this QR code at the reception or provider scanner.",
                    FontFactory.getFont(FontFactory.HELVETICA, 8, mutedGray));
            qrHint.setAlignment(Element.ALIGN_CENTER);
            qrHint.setSpacingBefore(6);
            qrCell.addElement(qrHint);

            split.addCell(qrCell);
            doc.add(split);

            Paragraph footer = new Paragraph(
                    "Generated by QueueFlow Smart Appointment & Queue Management Platform. "
                            + "Keep your booking reference (" + safe(appt.getBookingReference()) + ") for tracking or support.",
                    FontFactory.getFont(FontFactory.HELVETICA, 8, mutedGray)
            );
            footer.setAlignment(Element.ALIGN_CENTER);
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate PDF receipt: " + ex.getMessage(), ex);
        }
    }

    private void addStatBox(
            PdfPTable table,
            String label,
            String value,
            Color bg,
            Font labelFont,
            Font valueFont
    ) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(bg);
        cell.setBorderColor(new Color(226, 232, 240));
        cell.setPadding(10);
        Paragraph pLabel = new Paragraph(label, labelFont);
        pLabel.setSpacingAfter(4);
        cell.addElement(pLabel);
        cell.addElement(new Paragraph(value, valueFont));
        table.addCell(cell);
    }

    private void addInfoRow(PdfPTable table, String key, String value, Font keyFont, Font valueFont) {
        PdfPCell kCell = new PdfPCell(new Phrase(key, keyFont));
        kCell.setBorder(Rectangle.BOTTOM);
        kCell.setBorderColor(new Color(241, 245, 249));
        kCell.setPaddingTop(5);
        kCell.setPaddingBottom(5);
        table.addCell(kCell);

        PdfPCell vCell = new PdfPCell(new Phrase(value, valueFont));
        vCell.setBorder(Rectangle.BOTTOM);
        vCell.setBorderColor(new Color(241, 245, 249));
        vCell.setPaddingTop(5);
        vCell.setPaddingBottom(5);
        table.addCell(vCell);
    }

    private Image buildQrImage(String payload, int size) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(payload, BarcodeFormat.QR_CODE, size, size);
        ByteArrayOutputStream qrOut = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", qrOut);
        return Image.getInstance(qrOut.toByteArray());
    }

    private String safe(String val) {
        return val != null && !val.isBlank() ? val : "-";
    }
}
