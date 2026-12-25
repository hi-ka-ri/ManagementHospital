package ra.demo.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.response.PrescriptionVerificationResponse;
import ra.demo.model.entity.*;
import ra.demo.repository.DoctorProfileRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.PatientProfileRepository;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfPrescriptionService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter RX_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String RX_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String DEJAVU_REGULAR = "net/sf/jasperreports/fonts/dejavu/DejaVuSans.ttf";
    private static final String DEJAVU_BOLD = "net/sf/jasperreports/fonts/dejavu/DejaVuSans-Bold.ttf";

    private final MedicalRecordRepository medicalRecordRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final DoctorProfileRepository doctorProfileRepository;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl = "http://localhost:5173";

    /**
     * Generates a Vietnamese-font Electronic Prescription PDF with an embedded offline QR code
     * linking to the public prescription verification URL.
     */
    @Transactional
    public byte[] generatePrescriptionPdf(Long recordId, String requiredPatientUsername) {
        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án #" + recordId));

        if (requiredPatientUsername != null) {
            if (record.getPatient() == null || !requiredPatientUsername.equals(record.getPatient().getUsername())) {
                throw new ForbiddenException("Bạn chỉ có thể tải đơn thuốc của chính mình");
            }
        }

        if (record.getPrescribedMedicines() == null || record.getPrescribedMedicines().isEmpty()) {
            throw new ApiException("Hồ sơ khám này chưa có đơn thuốc nào để xuất PDF");
        }

        if (record.getPrescriptionCode() == null || record.getPrescriptionCode().isBlank()) {
            record.setPrescriptionCode(generateUniqueCode());
            medicalRecordRepository.save(record);
        }

        PatientProfile patientProfile = patientProfileRepository.findByUserId(record.getPatient().getId()).orElse(null);
        DoctorProfile doctorProfile = doctorProfileRepository.findByUserId(record.getDoctor().getId()).orElse(null);

        String baseUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        String verifyUrl = baseUrl + "/verify/prescription/" + record.getPrescriptionCode();

        return renderPrescriptionPdf(record, patientProfile, doctorProfile, verifyUrl);
    }

    /**
     * Public privacy-safe verification endpoint for pharmacies/patients scanning the prescription QR code.
     * Deliberately excludes sensitive PII (phone, CCCD, email) and private clinical notes/diagnosis.
     */
    @Transactional(readOnly = true)
    public PrescriptionVerificationResponse verifyPrescriptionCode(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim();
        if (code.isBlank()) {
            throw new ApiException("Vui lòng nhập mã đơn thuốc cần xác thực");
        }

        MedicalRecord record = medicalRecordRepository.findByPrescriptionCode(code)
                .or(() -> medicalRecordRepository.findByPrescriptionCode(code.toUpperCase(Locale.ROOT)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn thuốc điện tử hợp lệ với mã: " + code));

        PatientProfile patientProfile = record.getPatient() != null
                ? patientProfileRepository.findByUserId(record.getPatient().getId()).orElse(null)
                : null;
        DoctorProfile doctorProfile = record.getDoctor() != null
                ? doctorProfileRepository.findByUserId(record.getDoctor().getId()).orElse(null)
                : null;

        String rawName = patientProfile != null ? patientProfile.getFullName()
                : (record.getPatient() != null ? record.getPatient().getFullName() : "Bệnh nhân");
        String patientCode = patientProfile != null ? patientProfile.getPatientCode()
                : (record.getPatient() != null ? "BN-" + record.getPatient().getId() : "—");

        String specialtyName = "Đa khoa";
        if (record.getAppointment() != null && record.getAppointment().getSpecialty() != null) {
            specialtyName = record.getAppointment().getSpecialty().getName();
        } else if (doctorProfile != null && doctorProfile.getSpecialty() != null) {
            specialtyName = doctorProfile.getSpecialty().getName();
        }

        List<PrescriptionVerificationResponse.VerifiedMedicineItem> items = record.getPrescribedMedicines() == null
                ? List.of()
                : record.getPrescribedMedicines().stream()
                        .map(pm -> PrescriptionVerificationResponse.VerifiedMedicineItem.builder()
                                .medicineName(pm.getMedicine().getName())
                                .unit(pm.getMedicine().getUnit())
                                .quantity(pm.getQuantity())
                                .instruction(pm.getInstruction() != null && !pm.getInstruction().isBlank()
                                        ? pm.getInstruction()
                                        : "Dùng theo hướng dẫn trực tiếp của bác sĩ")
                                .build())
                        .collect(Collectors.toList());

        return PrescriptionVerificationResponse.builder()
                .valid(true)
                .prescriptionCode(record.getPrescriptionCode())
                .clinicName("Phòng khám Đa khoa MedCare+")
                .doctorName(record.getDoctor() != null ? record.getDoctor().getFullName() : "—")
                .doctorDegree(doctorProfile != null ? doctorProfile.getDegree() : "Bác sĩ chuyên khoa")
                .specialtyName(specialtyName)
                .patientCode(patientCode)
                .maskedPatientName(maskFullName(rawName))
                .issuedAt(record.getCreatedAt())
                .followUpDate(record.getFollowUpDate())
                .medicines(items)
                .privacyNotice("Để bảo vệ quyền riêng tư y tế, trang xác thực chỉ hiển thị thông tin đối chiếu hợp lệ của đơn thuốc và ẩn hoàn toàn SĐT, CCCD, địa chỉ và chẩn đoán chi tiết.")
                .build();
    }

    public String maskFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "***";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            String w = parts[0];
            return w.length() <= 2 ? w.charAt(0) + "*" : w.charAt(0) + "***" + w.charAt(w.length() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            if (i == 0 || i == parts.length - 1) {
                sb.append(parts[i]);
            } else {
                sb.append(parts[i].charAt(0)).append("***");
            }
        }
        return sb.toString();
    }

    private byte[] renderPrescriptionPdf(
            MedicalRecord record,
            PatientProfile patientProfile,
            DoctorProfile doctorProfile,
            String verifyUrl
    ) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            BaseFont regularBf = loadUnicodeBaseFont(DEJAVU_REGULAR, BaseFont.HELVETICA);
            BaseFont boldBf = loadUnicodeBaseFont(DEJAVU_BOLD, BaseFont.HELVETICA_BOLD);

            Font clinicFont = new Font(boldBf, 14.5f, Font.NORMAL, new Color(29, 78, 216));
            Font titleFont = new Font(boldBf, 15, Font.NORMAL, new Color(15, 23, 42));
            Font subFont = new Font(regularBf, 9f, Font.NORMAL, new Color(71, 85, 105));
            Font labelFont = new Font(boldBf, 9.5f, Font.NORMAL, new Color(30, 41, 59));
            Font bodyFont = new Font(regularBf, 9.5f, Font.NORMAL, new Color(15, 23, 42));
            Font alertFont = new Font(boldBf, 9.5f, Font.NORMAL, new Color(185, 28, 28));
            Font thFont = new Font(boldBf, 9.5f, Font.NORMAL, Color.WHITE);
            Font smallFont = new Font(regularBf, 8f, Font.NORMAL, new Color(100, 116, 139));

            // Clinic header
            Paragraph clinicHeader = new Paragraph("PHÒNG KHÁM ĐA KHOA MEDCARE+", clinicFont);
            clinicHeader.setAlignment(Element.ALIGN_CENTER);
            doc.add(clinicHeader);

            Paragraph clinicSub = new Paragraph(
                    "Địa chỉ: Số 128 Nguyễn Văn Cừ, Quận 5, TP. Hồ Chí Minh  |  Hotline: 1900 6868", subFont);
            clinicSub.setAlignment(Element.ALIGN_CENTER);
            clinicSub.setSpacingAfter(10f);
            doc.add(clinicSub);

            Paragraph title = new Paragraph("ĐƠN THUỐC ĐIỆN TỬ", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);

            Paragraph rxMeta = new Paragraph(
                    "Mã xác thực đơn thuốc: " + record.getPrescriptionCode()
                            + "   |   Ngày kê: "
                            + (record.getCreatedAt() != null ? record.getCreatedAt().format(DATE_TIME_FMT) : "-"),
                    subFont);
            rxMeta.setAlignment(Element.ALIGN_CENTER);
            rxMeta.setSpacingAfter(12f);
            doc.add(rxMeta);

            // Patient metadata
            String patientName = patientProfile != null ? patientProfile.getFullName() : record.getPatient().getFullName();
            String patientCode = patientProfile != null ? patientProfile.getPatientCode() : ("BN-" + record.getPatient().getId());
            String phone = patientProfile != null ? patientProfile.getPhone() : record.getPatient().getPhone();
            String dobGender = (patientProfile != null && patientProfile.getDateOfBirth() != null
                    ? patientProfile.getDateOfBirth().format(DATE_FMT) : "—")
                    + (patientProfile != null && patientProfile.getGender() != null ? " • " + patientProfile.getGender() : "");

            PdfPTable infoTable = new PdfPTable(new float[]{1.3f, 2.4f, 1.3f, 2.0f});
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(10f);

            addInfoCell(infoTable, "Họ tên bệnh nhân:", labelFont);
            addInfoCell(infoTable, patientName, labelFont);
            addInfoCell(infoTable, "Mã bệnh nhân:", labelFont);
            addInfoCell(infoTable, patientCode, bodyFont);

            addInfoCell(infoTable, "Ngày sinh / Giới:", labelFont);
            addInfoCell(infoTable, dobGender, bodyFont);
            addInfoCell(infoTable, "Số điện thoại:", labelFont);
            addInfoCell(infoTable, phone != null ? phone : "—", bodyFont);

            addInfoCell(infoTable, "Chẩn đoán:", labelFont);
            PdfPCell diagCell = new PdfPCell(new Phrase(record.getDiagnosis() != null ? record.getDiagnosis() : "—", bodyFont));
            diagCell.setColspan(3);
            diagCell.setBorder(Rectangle.BOTTOM);
            diagCell.setBorderColor(new Color(226, 232, 240));
            diagCell.setPaddingTop(5f);
            diagCell.setPaddingBottom(5f);
            infoTable.addCell(diagCell);

            if (patientProfile != null && patientProfile.getAllergies() != null && !patientProfile.getAllergies().isBlank()) {
                addInfoCell(infoTable, "Cảnh báo dị ứng:", alertFont);
                PdfPCell allergyCell = new PdfPCell(new Phrase(patientProfile.getAllergies(), alertFont));
                allergyCell.setColspan(3);
                allergyCell.setBackgroundColor(new Color(254, 242, 242));
                allergyCell.setBorder(Rectangle.BOTTOM);
                allergyCell.setBorderColor(new Color(252, 165, 165));
                allergyCell.setPadding(5f);
                infoTable.addCell(allergyCell);
            }

            doc.add(infoTable);

            // Medicines table
            Paragraph rxHeading = new Paragraph("CHỈ ĐỊNH THUỐC & HƯỚNG DẪN SỬ DỤNG", labelFont);
            rxHeading.setSpacingBefore(4f);
            rxHeading.setSpacingAfter(6f);
            doc.add(rxHeading);

            PdfPTable medTable = new PdfPTable(new float[]{0.6f, 2.8f, 0.9f, 0.9f, 3.3f});
            medTable.setWidthPercentage(100);
            medTable.setSpacingAfter(12f);

            Color headerBg = new Color(15, 118, 110);
            addHeaderCell(medTable, "STT", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(medTable, "Tên thuốc / Hàm lượng", thFont, headerBg, Element.ALIGN_LEFT);
            addHeaderCell(medTable, "ĐVT", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(medTable, "SL", thFont, headerBg, Element.ALIGN_CENTER);
            addHeaderCell(medTable, "Liều dùng & Cách uống", thFont, headerBg, Element.ALIGN_LEFT);

            int idx = 1;
            for (PrescribedMedicine pm : record.getPrescribedMedicines()) {
                addDataCell(medTable, String.valueOf(idx++), bodyFont, Element.ALIGN_CENTER);
                addDataCell(medTable, pm.getMedicine().getName(), labelFont, Element.ALIGN_LEFT);
                addDataCell(medTable, pm.getMedicine().getUnit(), bodyFont, Element.ALIGN_CENTER);
                addDataCell(medTable, String.valueOf(pm.getQuantity()), labelFont, Element.ALIGN_CENTER);
                addDataCell(medTable,
                        pm.getInstruction() != null && !pm.getInstruction().isBlank()
                                ? pm.getInstruction()
                                : "Uống theo chỉ dẫn của bác sĩ",
                        bodyFont, Element.ALIGN_LEFT);
            }
            doc.add(medTable);

            // Doctor advice & follow-up
            if (record.getDoctorAdvice() != null && !record.getDoctorAdvice().isBlank()) {
                Paragraph advice = new Paragraph("Lời dặn của bác sĩ: " + record.getDoctorAdvice(), bodyFont);
                advice.setSpacingAfter(6f);
                doc.add(advice);
            }
            if (record.getFollowUpDate() != null) {
                Paragraph followUp = new Paragraph(
                        "Ngày hẹn tái khám: " + record.getFollowUpDate().format(DATE_FMT)
                                + " (Vui lòng mang theo đơn thuốc này khi tái khám)",
                        labelFont);
                followUp.setSpacingAfter(12f);
                doc.add(followUp);
            }

            // Bottom split: Left = Embedded Offline QR Code | Right = Doctor Signature
            PdfPTable footerTable = new PdfPTable(new float[]{1.2f, 1.3f});
            footerTable.setWidthPercentage(100);
            footerTable.setSpacingBefore(10f);

            // QR cell
            PdfPCell qrCell = new PdfPCell();
            qrCell.setBorder(Rectangle.BOX);
            qrCell.setBorderColor(new Color(203, 213, 225));
            qrCell.setPadding(8f);
            qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);

            byte[] qrPng = generateQrPng(verifyUrl, 130);
            Image qrImg = Image.getInstance(qrPng);
            qrImg.scaleToFit(105, 105);
            qrImg.setAlignment(Element.ALIGN_CENTER);
            qrCell.addElement(qrImg);

            Paragraph qrCaption = new Paragraph(
                    "Quét mã QR để xác thực đơn thuốc hợp lệ\nMã: " + record.getPrescriptionCode(),
                    smallFont);
            qrCaption.setAlignment(Element.ALIGN_CENTER);
            qrCaption.setSpacingBefore(4f);
            qrCell.addElement(qrCaption);
            footerTable.addCell(qrCell);

            // Signature cell
            String degree = doctorProfile != null && doctorProfile.getDegree() != null
                    ? doctorProfile.getDegree() + " " : "";
            String specialty = doctorProfile != null && doctorProfile.getSpecialty() != null
                    ? doctorProfile.getSpecialty().getName()
                    : (record.getAppointment() != null && record.getAppointment().getSpecialty() != null
                            ? record.getAppointment().getSpecialty().getName() : "Bác sĩ điều trị");
            String dateStr = record.getCreatedAt() != null ? record.getCreatedAt().format(DATE_FMT) : "-";

            PdfPCell sigCell = new PdfPCell();
            sigCell.setBorder(Rectangle.NO_BORDER);
            sigCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            sigCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            sigCell.setPadding(10f);

            Paragraph sigText = new Paragraph(
                    "Ngày " + dateStr + "\nBÁC SĨ KÊ ĐƠN\n(Ký, ghi rõ họ tên)\n\n\n\n"
                            + degree + record.getDoctor().getFullName() + "\n" + specialty,
                    bodyFont);
            sigText.setAlignment(Element.ALIGN_CENTER);
            sigCell.addElement(sigText);
            footerTable.addCell(sigCell);

            doc.add(footerTable);

            Paragraph note = new Paragraph(
                    "\n* Lưu ý: Không tự ý thay đổi liều lượng hoặc mua thêm thuốc ngoài đơn. "
                            + "Đơn thuốc điện tử có thể kiểm tra trực tuyến tại: " + verifyUrl,
                    smallFont);
            note.setAlignment(Element.ALIGN_CENTER);
            doc.add(note);

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            log.error("Failed to generate prescription PDF for record {}", record.getId(), ex);
            throw new IllegalStateException("Không thể xuất file PDF đơn thuốc", ex);
        }
    }

    private byte[] generateQrPng(String content, int size) throws Exception {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 1);

        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints);
        ByteArrayOutputStream qrOut = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", qrOut);
        return qrOut.toByteArray();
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

    private String generateUniqueCode() {
        String datePart = LocalDateTime.now().format(RX_DATE_FMT);
        for (int i = 0; i < 20; i++) {
            StringBuilder sb = new StringBuilder(5);
            for (int j = 0; j < 5; j++) {
                sb.append(RX_CHARS.charAt(SECURE_RANDOM.nextInt(RX_CHARS.length())));
            }
            String code = "RX-" + datePart + "-" + sb;
            if (!medicalRecordRepository.existsByPrescriptionCode(code)) {
                return code;
            }
        }
        return "RX-" + datePart + "-" + (System.currentTimeMillis() % 100000);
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

    private void addDataCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(6f);
        cell.setBorderColor(new Color(203, 213, 225));
        table.addCell(cell);
    }
}
