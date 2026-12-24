package ra.demo.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.entity.*;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.InvoiceType;
import ra.demo.model.enums.PaymentMethod;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.DoctorProfileRepository;
import ra.demo.repository.InvoiceRepository;
import ra.demo.repository.MedicalRecordRepository;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfInvoiceService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String DEJAVU_REGULAR = "net/sf/jasperreports/fonts/dejavu/DejaVuSans.ttf";
    private static final String DEJAVU_BOLD = "net/sf/jasperreports/fonts/dejavu/DejaVuSans-Bold.ttf";

    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final DoctorProfileRepository doctorProfileRepository;

    @Transactional(readOnly = true)
    public byte[] generateInvoicePdf(String invoiceCode, String requiredPatientUsername) {
        Invoice invoice = invoiceRepository.findByInvoiceCode(invoiceCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn: " + invoiceCode));

        Appointment appt = invoice.getAppointment();
        if (requiredPatientUsername != null) {
            if (appt.getPatient() == null || !requiredPatientUsername.equals(appt.getPatient().getUsername())) {
                throw new ForbiddenException("Bạn chỉ có thể tải hóa đơn của chính mình");
            }
        }

        MedicalRecord record = invoice.getMedicalRecord();
        if (record == null && invoice.getInvoiceType() != InvoiceType.CONSULTATION) {
            record = medicalRecordRepository.findByAppointmentId(appt.getId()).orElse(null);
        }

        return renderPdf(invoice, appt, record);
    }

    /**
     * Generates a single combined Vietnamese-font PDF invoice summarizing BOTH consultation fee
     * and all prescribed medicines for an appointment.
     */
    @Transactional(readOnly = true)
    public byte[] generateCombinedAppointmentPdf(Long appointmentId, String requiredPatientUsername) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám #" + appointmentId));
        if (requiredPatientUsername != null) {
            if (appt.getPatient() == null || !requiredPatientUsername.equals(appt.getPatient().getUsername())) {
                throw new ForbiddenException("Bạn chỉ có thể tải hóa đơn tổng hợp của chính mình");
            }
        }

        List<Invoice> invoices = invoiceRepository.findByAppointmentIdOrderByCreatedAtAsc(appointmentId);
        if (invoices.isEmpty()) {
            throw new ResourceNotFoundException("Lịch khám #" + appointmentId + " chưa có hóa đơn nào");
        }

        Invoice consultInv = invoices.stream()
                .filter(i -> i.getInvoiceType() == InvoiceType.CONSULTATION || i.getInvoiceType() == InvoiceType.COMBINED)
                .findFirst().orElse(null);
        Invoice medInv = invoices.stream()
                .filter(i -> i.getInvoiceType() == InvoiceType.MEDICINE)
                .findFirst().orElse(null);
        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId).orElse(null);

        double consultFee = consultInv != null ? consultInv.getAmount() : 0.0;
        double medFee = medInv != null ? medInv.getAmount() : 0.0;
        boolean allPaid = invoices.stream().allMatch(i -> i.getStatus() == InvoiceStatus.PAID);
        boolean anyCancelled = invoices.stream().allMatch(i -> i.getStatus() == InvoiceStatus.CANCELLED);
        Invoice primary = consultInv != null ? consultInv : invoices.get(0);

        Invoice synthetic = Invoice.builder()
                .invoiceCode("INV-TOTAL-" + (appt.getBookingCode() != null ? appt.getBookingCode() : appointmentId))
                .appointment(appt)
                .medicalRecord(record)
                .invoiceType(InvoiceType.COMBINED)
                .consultationFee(consultFee)
                .medicineFee(medFee)
                .amount(consultFee + medFee)
                .paymentMethod(primary.getPaymentMethod())
                .paymentGateway(primary.getPaymentGateway())
                .status(anyCancelled ? InvoiceStatus.CANCELLED : (allPaid ? InvoiceStatus.PAID : InvoiceStatus.UNPAID))
                .confirmedBy(primary.getConfirmedBy())
                .paidAt(allPaid ? (medInv != null && medInv.getPaidAt() != null ? medInv.getPaidAt() : primary.getPaidAt()) : null)
                .createdAt(primary.getCreatedAt())
                .build();

        return renderPdf(synthetic, appt, record);
    }

    private byte[] renderPdf(Invoice invoice, Appointment appt, MedicalRecord record) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            BaseFont regularBf = loadUnicodeBaseFont(DEJAVU_REGULAR, BaseFont.HELVETICA);
            BaseFont boldBf = loadUnicodeBaseFont(DEJAVU_BOLD, BaseFont.HELVETICA_BOLD);

            Font clinicFont = new Font(boldBf, 15, Font.NORMAL, new Color(29, 78, 216));
            Font titleFont = new Font(boldBf, 14, Font.NORMAL, new Color(15, 23, 42));
            Font subFont = new Font(regularBf, 9.5f, Font.NORMAL, new Color(71, 85, 105));
            Font labelFont = new Font(boldBf, 9.5f, Font.NORMAL, new Color(30, 41, 59));
            Font bodyFont = new Font(regularBf, 9.5f, Font.NORMAL, new Color(15, 23, 42));
            Font thFont = new Font(boldBf, 9.5f, Font.NORMAL, Color.WHITE);
            Font totalFont = new Font(boldBf, 11.5f, Font.NORMAL, new Color(29, 78, 216));

            // Header
            Paragraph clinicHeader = new Paragraph("PHÒNG KHÁM ĐA KHOA MEDCARE+", clinicFont);
            clinicHeader.setAlignment(Element.ALIGN_CENTER);
            doc.add(clinicHeader);

            Paragraph clinicInfo = new Paragraph(
                    "Địa chỉ: Số 128 Nguyễn Văn Cừ, Quận 5, TP. Hồ Chí Minh  |  Hotline: 1900 6868", subFont);
            clinicInfo.setAlignment(Element.ALIGN_CENTER);
            clinicInfo.setSpacingAfter(12f);
            doc.add(clinicInfo);

            String docTitle = switch (invoice.getInvoiceType()) {
                case MEDICINE -> "HÓA ĐƠN THANH TOÁN TIỀN THUỐC";
                case COMBINED -> "HÓA ĐƠN THANH TOÁN KHÁM BỆNH & THUỐC";
                default -> "HÓA ĐƠN THANH TOÁN PHÍ KHÁM BỆNH";
            };
            Paragraph title = new Paragraph(docTitle, titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(4f);
            doc.add(title);

            Paragraph codeLine = new Paragraph(
                    "Mã hóa đơn: " + invoice.getInvoiceCode()
                            + (appt.getBookingCode() != null ? "   |   Mã đặt lịch: " + appt.getBookingCode() : ""),
                    subFont);
            codeLine.setAlignment(Element.ALIGN_CENTER);
            codeLine.setSpacingAfter(14f);
            doc.add(codeLine);

            // Patient & Appointment metadata table
            String patientName = appt.getGuestFullName() != null ? appt.getGuestFullName()
                    : (appt.getPatient() != null ? appt.getPatient().getFullName() : "Khách hàng");
            String patientPhone = appt.getGuestPhone() != null ? appt.getGuestPhone()
                    : (appt.getPatient() != null ? appt.getPatient().getPhone() : "-");
            String roomNumber = appt.getSpecialty() != null ? appt.getSpecialty().getRoomNumber() : "-";
            if (appt.getDoctor() != null) {
                roomNumber = doctorProfileRepository.findByUserId(appt.getDoctor().getId())
                        .map(DoctorProfile::resolveRoomNumber)
                        .orElse(roomNumber);
            }

            PdfPTable infoTable = new PdfPTable(new float[]{1.2f, 2.3f, 1.3f, 2.2f});
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(14f);

            addInfoCell(infoTable, "Bệnh nhân:", labelFont);
            addInfoCell(infoTable, patientName, bodyFont);
            addInfoCell(infoTable, "Trạng thái:", labelFont);
            addInfoCell(infoTable, formatInvoiceStatus(invoice.getStatus()), labelFont);

            addInfoCell(infoTable, "Số điện thoại:", labelFont);
            addInfoCell(infoTable, patientPhone != null ? patientPhone : "-", bodyFont);
            addInfoCell(infoTable, "Phương thức:", labelFont);
            addInfoCell(infoTable, formatPaymentMethod(invoice), bodyFont);

            addInfoCell(infoTable, "Chuyên khoa:", labelFont);
            addInfoCell(infoTable, appt.getSpecialty() != null ? appt.getSpecialty().getName() : "Khám đa khoa", bodyFont);
            addInfoCell(infoTable, "Phòng khám:", labelFont);
            addInfoCell(infoTable, roomNumber != null ? roomNumber : "-", bodyFont);

            addInfoCell(infoTable, "Bác sĩ khám:", labelFont);
            addInfoCell(infoTable, appt.getDoctor() != null ? appt.getDoctor().getFullName() : "-", bodyFont);
            addInfoCell(infoTable, "Giờ hẹn khám:", labelFont);
            addInfoCell(infoTable, appt.getAppointmentTime() != null ? appt.getAppointmentTime().format(DATE_TIME_FMT) : "-", bodyFont);

            addInfoCell(infoTable, "Ngày lập HĐ:", labelFont);
            addInfoCell(infoTable, invoice.getCreatedAt() != null ? invoice.getCreatedAt().format(DATE_TIME_FMT) : "-", bodyFont);
            addInfoCell(infoTable, "Thanh toán lúc:", labelFont);
            addInfoCell(infoTable, invoice.getPaidAt() != null ? invoice.getPaidAt().format(DATE_TIME_FMT) : "Chưa thanh toán", bodyFont);

            doc.add(infoTable);

            // Line items table
            PdfPTable itemsTable = new PdfPTable(new float[]{0.6f, 3.4f, 1.0f, 0.9f, 1.4f, 1.6f});
            itemsTable.setWidthPercentage(100);
            itemsTable.setSpacingAfter(12f);

            Color headerBg = new Color(30, 64, 175);
            addHeaderCell(itemsTable, "STT", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(itemsTable, "Nội dung dịch vụ / Tên thuốc", thFont, headerBg, Element.ALIGN_LEFT);
            addHeaderCell(itemsTable, "ĐVT", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(itemsTable, "SL", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(itemsTable, "Đơn giá", thFont, headerBg, Element.ALIGN_RIGHT);
            addHeaderCell(itemsTable, "Thành tiền", thFont, headerBg, Element.ALIGN_RIGHT);

            int stt = 1;
            double consultationFee = invoice.getConsultationFee() != null ? invoice.getConsultationFee() : 0.0;
            if (invoice.getInvoiceType() == InvoiceType.CONSULTATION || (invoice.getInvoiceType() == InvoiceType.COMBINED && consultationFee > 0)) {
                double fee = consultationFee > 0 ? consultationFee : invoice.getAmount();
                String specName = appt.getSpecialty() != null ? appt.getSpecialty().getName() : "Đa khoa";
                addItemRow(itemsTable, stt++, "Phí khám chuyên khoa " + specName, "Lần", "1", formatVnd(fee), formatVnd(fee), bodyFont);
            }

            if (record != null && record.getPrescribedMedicines() != null && !record.getPrescribedMedicines().isEmpty()
                    && (invoice.getInvoiceType() == InvoiceType.MEDICINE || invoice.getInvoiceType() == InvoiceType.COMBINED)) {
                List<PrescribedMedicine> meds = record.getPrescribedMedicines();
                for (PrescribedMedicine pm : meds) {
                    Medicine m = pm.getMedicine();
                    double lineTotal = m.getPrice() * pm.getQuantity();
                    String desc = m.getName();
                    if (pm.getInstruction() != null && !pm.getInstruction().isBlank()) {
                        desc += "\n(" + pm.getInstruction() + ")";
                    }
                    addItemRow(itemsTable, stt++, desc, m.getUnit(), String.valueOf(pm.getQuantity()),
                            formatVnd(m.getPrice()), formatVnd(lineTotal), bodyFont);
                }
            } else if (invoice.getInvoiceType() == InvoiceType.MEDICINE) {
                addItemRow(itemsTable, stt++, "Chi phí thuốc kê đơn theo bệnh án", "Đơn", "1",
                        formatVnd(invoice.getAmount()), formatVnd(invoice.getAmount()), bodyFont);
            }

            doc.add(itemsTable);

            // Grand Total box
            PdfPTable totalTable = new PdfPTable(new float[]{4.5f, 2.5f});
            totalTable.setWidthPercentage(100);
            totalTable.setSpacingAfter(18f);

            PdfPCell lblCell = new PdfPCell(new Phrase("TỔNG CỘNG THANH TOÁN:", totalFont));
            lblCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            lblCell.setPadding(8f);
            lblCell.setBackgroundColor(new Color(239, 246, 255));
            lblCell.setBorderColor(new Color(191, 219, 254));
            totalTable.addCell(lblCell);

            PdfPCell valCell = new PdfPCell(new Phrase(formatVnd(invoice.getAmount()), totalFont));
            valCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            valCell.setPadding(8f);
            valCell.setBackgroundColor(new Color(239, 246, 255));
            valCell.setBorderColor(new Color(191, 219, 254));
            totalTable.addCell(valCell);

            doc.add(totalTable);

            // Signature / Cashier footer
            PdfPTable sigTable = new PdfPTable(new float[]{1f, 1f});
            sigTable.setWidthPercentage(100);
            sigTable.setSpacingBefore(10f);

            PdfPCell leftSig = new PdfPCell(new Phrase(
                    "Bệnh nhân / Người nộp tiền\n(Ký, ghi rõ họ tên)\n\n\n" + patientName, bodyFont));
            leftSig.setHorizontalAlignment(Element.ALIGN_CENTER);
            leftSig.setBorder(Rectangle.NO_BORDER);
            sigTable.addCell(leftSig);

            String cashierLine = invoice.getConfirmedBy() != null
                    ? invoice.getConfirmedBy().getFullName()
                    : (invoice.getStatus() == InvoiceStatus.PAID ? "Xác nhận tự động (Cổng thanh toán)" : "Bộ phận Thu ngân");
            PdfPCell rightSig = new PdfPCell(new Phrase(
                    "Đại diện Phòng khám / Thu ngân\n(Ký, đóng dấu)\n\n\n" + cashierLine, bodyFont));
            rightSig.setHorizontalAlignment(Element.ALIGN_CENTER);
            rightSig.setBorder(Rectangle.NO_BORDER);
            sigTable.addCell(rightSig);

            doc.add(sigTable);

            Paragraph footer = new Paragraph(
                    "\nCảm ơn Quý khách đã tin tưởng Phòng khám Đa khoa MedCare+. Hóa đơn điện tử được xuất tự động từ hệ thống.",
                    subFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            log.error("Failed to generate invoice PDF for {}", invoice.getInvoiceCode(), ex);
            throw new IllegalStateException("Không thể xuất file PDF hóa đơn", ex);
        }
    }

    private BaseFont loadUnicodeBaseFont(String classpathFont, String fallbackBuiltIn) {
        try {
            ClassPathResource resource = new ClassPathResource(classpathFont);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    byte[] fontBytes = is.readAllBytes();
                    String fileName = classpathFont.substring(classpathFont.lastIndexOf('/') + 1);
                    return BaseFont.createFont(fileName, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, fontBytes, null);
                }
            }
        } catch (Exception ex) {
            log.warn("Could not load classpath font {}, falling back to {}: {}", classpathFont, fallbackBuiltIn, ex.getMessage());
        }
        try {
            return BaseFont.createFont(fallbackBuiltIn, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể khởi tạo font PDF", e);
        }
    }

    private void addInfoCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(new Color(226, 232, 240));
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(3f);
        cell.setPaddingRight(3f);
        table.addCell(cell);
    }

    private void addHeaderCell(PdfPTable table, String text, Font font, Color bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setHorizontalAlignment(align);
        cell.setPadding(6f);
        cell.setBorderColor(bg);
        table.addCell(cell);
    }

    private void addItemRow(PdfPTable table, int stt, String desc, String unit, String qty, String unitPrice, String total, Font font) {
        addDataCell(table, String.valueOf(stt), font, Element.ALIGN_CENTER);
        addDataCell(table, desc, font, Element.ALIGN_LEFT);
        addDataCell(table, unit, font, Element.ALIGN_CENTER);
        addDataCell(table, qty, font, Element.ALIGN_CENTER);
        addDataCell(table, unitPrice, font, Element.ALIGN_RIGHT);
        addDataCell(table, total, font, Element.ALIGN_RIGHT);
    }

    private void addDataCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(6f);
        cell.setBorderColor(new Color(203, 213, 225));
        table.addCell(cell);
    }

    private String formatVnd(Double amount) {
        if (amount == null) return "0 VNĐ";
        NumberFormat nf = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(Math.round(amount)) + " VNĐ";
    }

    private String formatInvoiceStatus(InvoiceStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case PAID -> "ĐÃ THANH TOÁN";
            case UNPAID -> "CHƯA THANH TOÁN";
            case CANCELLED -> "ĐÃ HỦY";
        };
    }

    private String formatPaymentMethod(Invoice invoice) {
        if (invoice.getPaymentGateway() != null) {
            return switch (invoice.getPaymentGateway()) {
                case VNPAY -> "VNPay Sandbox (HMAC)";
                case MOMO -> "MoMo Sandbox (HMAC)";
                case VIETQR -> "Chuyển khoản VietQR";
                case CASH -> "Tiền mặt tại quầy";
            };
        }
        return invoice.getPaymentMethod() == PaymentMethod.QR_TRANSFER ? "Chuyển khoản QR" : "Tiền mặt tại quầy";
    }
}
