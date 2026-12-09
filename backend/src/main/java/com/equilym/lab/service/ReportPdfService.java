package com.equilym.lab.service;

import com.equilym.lab.entity.PathologyTest;
import com.equilym.lab.entity.TestOrder;
import com.equilym.lab.entity.TestResult;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class ReportPdfService {
    private static final Color BRAND_NAVY = new Color(18, 45, 80);
    private static final Color TEXT_DARK = new Color(25, 46, 72);
    private static final Color TEXT_MUTED = new Color(78, 107, 133);
    private static final Color BORDER = new Color(220, 228, 237);
    private static final Color TINT_BG = new Color(241, 246, 252);
    private static final Color COMPLETED_BG = new Color(226, 244, 235);
    private static final Color COMPLETED_FG = new Color(28, 101, 71);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z", Locale.ENGLISH);

    private final String labName;
    private final ZoneId zone;

    public ReportPdfService(@Value("${lab.name:Equilym Pathology Laboratory}") String labName,
                            @Value("${lab.zone:Asia/Kolkata}") String zone) {
        this.labName = labName;
        this.zone = ZoneId.of(zone);
    }

    public byte[] render(TestOrder order, TestResult result) {
        PathologyTest test = order.getTest();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 38, 38, 38, 38);

        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, BRAND_NAVY);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 10, TEXT_MUTED);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BRAND_NAVY);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, TEXT_MUTED);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, TEXT_DARK);
            Font valueBoldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, TEXT_DARK);
            Font tableHeadFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, Color.WHITE);
            Font badgeFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, COMPLETED_FG);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, TEXT_MUTED);

            // Header bar
            PdfPTable header = new PdfPTable(new float[]{3.2f, 1.3f});
            header.setWidthPercentage(100);

            PdfPCell brandCell = new PdfPCell();
            brandCell.setBorder(Rectangle.BOTTOM);
            brandCell.setBorderColor(BRAND_NAVY);
            brandCell.setBorderWidthBottom(2f);
            brandCell.setPaddingBottom(12);
            brandCell.addElement(new Paragraph(labName, titleFont));
            Paragraph sub = new Paragraph("Diagnostic Pathology & Clinical Laboratory Report", subtitleFont);
            sub.setSpacingBefore(3);
            brandCell.addElement(sub);
            header.addCell(brandCell);

            PdfPCell badgeCell = new PdfPCell();
            badgeCell.setBorder(Rectangle.BOTTOM);
            badgeCell.setBorderColor(BRAND_NAVY);
            badgeCell.setBorderWidthBottom(2f);
            badgeCell.setPaddingBottom(12);
            badgeCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            badgeCell.setVerticalAlignment(Element.ALIGN_BOTTOM);

            PdfPTable statusBox = new PdfPTable(1);
            statusBox.setWidthPercentage(90);
            statusBox.setHorizontalAlignment(Element.ALIGN_RIGHT);
            PdfPCell pill = new PdfPCell(new Phrase("STATUS: " + order.getStatus().name(), badgeFont));
            pill.setBackgroundColor(COMPLETED_BG);
            pill.setBorderColor(COMPLETED_FG);
            pill.setBorderWidth(0.75f);
            pill.setPadding(6);
            pill.setHorizontalAlignment(Element.ALIGN_CENTER);
            statusBox.addCell(pill);
            badgeCell.addElement(statusBox);

            Paragraph ordNum = new Paragraph("Order #: " + order.getOrderNumber(), valueBoldFont);
            ordNum.setAlignment(Element.ALIGN_RIGHT);
            ordNum.setSpacingBefore(6);
            badgeCell.addElement(ordNum);
            header.addCell(badgeCell);

            doc.add(header);

            // Patient & Order Details
            Paragraph patientHeading = new Paragraph("PATIENT & ORDER DETAILS", sectionFont);
            patientHeading.setSpacingBefore(18);
            patientHeading.setSpacingAfter(8);
            doc.add(patientHeading);

            PdfPTable meta = new PdfPTable(new float[]{1f, 1.4f, 1f, 1.4f});
            meta.setWidthPercentage(100);
            addMetaPair(meta, "Patient Name", order.getPatientName(), labelFont, valueBoldFont);
            addMetaPair(meta, "Order Number", order.getOrderNumber(), labelFont, valueBoldFont);
            addMetaPair(meta, "Phone Number", order.getPhone(), labelFont, valueFont);
            addMetaPair(meta, "Order Date", DATE_FMT.format(order.getOrderDate()), labelFont, valueFont);
            addMetaPair(meta, "Sample Type", test.getSampleType(), labelFont, valueFont);
            addMetaPair(meta, "Completed At", TIME_FMT.format(result.getCompletedAt().atZone(zone)), labelFont, valueFont);
            addMetaPair(meta, "Test Code", test.getCode(), labelFont, valueFont);
            addMetaPair(meta, "Report Status", order.getStatus().name(), labelFont, badgeFont);
            doc.add(meta);

            // Analytical Result Table
            Paragraph resultHeading = new Paragraph("LABORATORY TEST RESULT", sectionFont);
            resultHeading.setSpacingBefore(20);
            resultHeading.setSpacingAfter(8);
            doc.add(resultHeading);

            PdfPTable resultsTable = new PdfPTable(new float[]{1.8f, 1.0f, 1.4f, 1.6f});
            resultsTable.setWidthPercentage(100);
            addHeaderCell(resultsTable, "Test Name", tableHeadFont);
            addHeaderCell(resultsTable, "Sample Type", tableHeadFont);
            addHeaderCell(resultsTable, "Observed Result", tableHeadFont);
            addHeaderCell(resultsTable, "Normal Range", tableHeadFont);

            addBodyCell(resultsTable, test.getName() + " (" + test.getCode() + ")", valueFont, false);
            addBodyCell(resultsTable, test.getSampleType(), valueFont, false);
            addBodyCell(resultsTable, result.getResultValue(), valueBoldFont, true);
            addBodyCell(resultsTable, test.getNormalRange(), valueFont, false);
            doc.add(resultsTable);

            // Technician Notes
            Paragraph notesHeading = new Paragraph("TECHNICIAN NOTES", sectionFont);
            notesHeading.setSpacingBefore(18);
            notesHeading.setSpacingAfter(8);
            doc.add(notesHeading);

            String notesText = (result.getTechnicianNotes() == null || result.getTechnicianNotes().isBlank())
                    ? "None recorded."
                    : result.getTechnicianNotes();
            PdfPTable notesBox = new PdfPTable(1);
            notesBox.setWidthPercentage(100);
            PdfPCell notesCell = new PdfPCell(new Phrase(notesText, valueFont));
            notesCell.setBackgroundColor(TINT_BG);
            notesCell.setBorderColor(BORDER);
            notesCell.setBorderWidth(1f);
            notesCell.setPadding(12);
            notesBox.addCell(notesCell);
            doc.add(notesBox);

            // Footer
            PdfPTable footer = new PdfPTable(new float[]{1f, 1f});
            footer.setWidthPercentage(100);
            footer.setSpacingBefore(28);

            PdfPCell leftFoot = new PdfPCell(new Phrase("Generated by " + labName + " Management System", footerFont));
            leftFoot.setBorder(Rectangle.TOP);
            leftFoot.setBorderColor(BORDER);
            leftFoot.setPaddingTop(8);
            footer.addCell(leftFoot);

            PdfPCell rightFoot = new PdfPCell(new Phrase("Order Reference: " + order.getOrderNumber(), footerFont));
            rightFoot.setBorder(Rectangle.TOP);
            rightFoot.setBorderColor(BORDER);
            rightFoot.setPaddingTop(8);
            rightFoot.setHorizontalAlignment(Element.ALIGN_RIGHT);
            footer.addCell(rightFoot);

            doc.add(footer);
            doc.close();
            return out.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Failed to generate pathology PDF report.", ex);
        }
    }

    private static void addMetaPair(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell l = new PdfPCell(new Phrase(label, labelFont));
        l.setBackgroundColor(TINT_BG);
        l.setBorderColor(BORDER);
        l.setPadding(8);
        table.addCell(l);

        PdfPCell v = new PdfPCell(new Phrase(value, valueFont));
        v.setBorderColor(BORDER);
        v.setPadding(8);
        table.addCell(v);
    }

    private static void addHeaderCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(BRAND_NAVY);
        cell.setBorderColor(BRAND_NAVY);
        cell.setPadding(9);
        table.addCell(cell);
    }

    private static void addBodyCell(PdfPTable table, String text, Font font, boolean highlight) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(BORDER);
        cell.setPadding(10);
        if (highlight) cell.setBackgroundColor(TINT_BG);
        table.addCell(cell);
    }
}
