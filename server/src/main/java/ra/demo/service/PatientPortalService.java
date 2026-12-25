package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.PatientPortalOverviewResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.InvoiceType;
import ra.demo.repository.*;
import ra.demo.service.ai.AiRateLimiter;
import ra.demo.service.ai.LlmClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PatientPortalService {

    private static final String PRESCRIPTION_EXPLAIN_SYSTEM_PROMPT =
            "Bạn là Trợ lý AI giải thích đơn thuốc của Phòng khám Đa khoa MedCare+.\n"
                    + "Nguyên tắc bắt buộc:\n"
                    + "1. CHỈ giải thích dễ hiểu công dụng nhóm thuốc phổ thông, thời điểm uống và lưu ý dựa NGUYÊN VĂN trên đơn thuốc bác sĩ đã kê.\n"
                    + "2. TUYỆT ĐỐI KHÔNG tự ý thay đổi liều lượng, KHÔNG khuyên ngừng thuốc, KHÔNG gợi ý mua thêm thuốc ngoài đơn.\n"
                    + "3. Luôn nhắc bệnh nhân tuân thủ đúng chỉ dẫn của bác sĩ khám và liên hệ ngay bác sĩ nếu có biểu hiện bất thường (dị ứng, nổi mẩn, khó thở...).\n"
                    + "4. Trả lời rõ ràng, ngắn gọn bằng tiếng Việt (markdown dễ đọc).";

    private static final String DISCLAIMER =
            "\n\n---\n⚠️ *Lưu ý: Phần giải thích chỉ giúp bạn hiểu rõ hơn hướng dẫn trong đơn thuốc bác sĩ đã kê, "
                    + "không thay thế tư vấn y khoa trực tiếp. Tuyệt đối không tự ý thay đổi liều lượng hoặc mua thêm thuốc ngoài đơn.*";

    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final InvoiceRepository invoiceRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final LlmClient llmClient;
    private final AiRateLimiter aiRateLimiter;

    @Transactional(readOnly = true)
    public PatientPortalOverviewResponse getOverview(String username) {
        User patient = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản bệnh nhân"));

        Optional<PatientProfile> profileOpt = patientProfileRepository.findByUserId(patient.getId());

        List<Appointment> appointments = appointmentRepository.findByPatientIdOrderByAppointmentTimeDesc(patient.getId());
        List<PatientPortalOverviewResponse.VisitItem> visits = new ArrayList<>();

        for (Appointment a : appointments) {
            List<Invoice> apptInvoices = invoiceRepository.findByAppointmentIdOrderByCreatedAtAsc(a.getId());
            Optional<Invoice> consultInvoiceOpt = apptInvoices.stream()
                    .filter(inv -> inv.getInvoiceType() == InvoiceType.CONSULTATION || inv.getInvoiceType() == InvoiceType.COMBINED)
                    .findFirst()
                    .or(() -> apptInvoices.stream().findFirst());
            Optional<Invoice> medInvoiceOpt = apptInvoices.stream()
                    .filter(inv -> inv.getInvoiceType() == InvoiceType.MEDICINE)
                    .findFirst();
            Optional<MedicalRecord> recordOpt = medicalRecordRepository.findByAppointmentId(a.getId());

            String roomNumber = a.getSpecialty() != null ? a.getSpecialty().getRoomNumber() : null;
            if (a.getDoctor() != null) {
                roomNumber = doctorProfileRepository.findByUserId(a.getDoctor().getId())
                        .map(DoctorProfile::resolveRoomNumber)
                        .orElse(roomNumber);
            }

            MedicalRecordResponse recordDto = recordOpt.map(ResponseMapper::toRecord).orElse(null);

            visits.add(PatientPortalOverviewResponse.VisitItem.builder()
                    .appointmentId(a.getId())
                    .bookingCode(a.getBookingCode())
                    .appointmentTime(a.getAppointmentTime())
                    .appointmentStatus(a.getStatus())
                    .specialtyName(a.getSpecialty() != null ? a.getSpecialty().getName() : "Khám đa khoa")
                    .roomNumber(roomNumber)
                    .doctorName(a.getDoctor() != null ? a.getDoctor().getFullName() : null)
                    .symptomDescription(a.getSymptomDescription())
                    .invoiceCode(consultInvoiceOpt.map(Invoice::getInvoiceCode).orElse(null))
                    .invoiceAmount(consultInvoiceOpt.map(Invoice::getAmount).orElse(null))
                    .invoiceStatus(consultInvoiceOpt.map(Invoice::getStatus).orElse(null))
                    .paymentMethod(consultInvoiceOpt.map(Invoice::getPaymentMethod).orElse(a.getPaymentMethod()))
                    .paidAt(consultInvoiceOpt.map(Invoice::getPaidAt).orElse(null))
                    .medicineInvoiceCode(medInvoiceOpt.map(Invoice::getInvoiceCode).orElse(null))
                    .medicineInvoiceAmount(medInvoiceOpt.map(Invoice::getAmount).orElse(null))
                    .medicineInvoiceStatus(medInvoiceOpt.map(Invoice::getStatus).orElse(null))
                    .medicineInvoicePaidAt(medInvoiceOpt.map(Invoice::getPaidAt).orElse(null))
                    .medicalRecord(recordDto)
                    .build());
        }

        return PatientPortalOverviewResponse.builder()
                .patientCode(profileOpt.map(PatientProfile::getPatientCode).orElse("BN-" + patient.getId()))
                .fullName(profileOpt.map(PatientProfile::getFullName).orElse(patient.getFullName()))
                .username(patient.getUsername())
                .phone(profileOpt.map(PatientProfile::getPhone).orElse(patient.getPhone()))
                .cccd(profileOpt.map(PatientProfile::getCccd).orElse(null))
                .dateOfBirth(profileOpt.map(PatientProfile::getDateOfBirth).orElse(null))
                .gender(profileOpt.map(PatientProfile::getGender).orElse(null))
                .email(profileOpt.map(PatientProfile::getEmail).orElse(patient.getEmail()))
                .allergies(profileOpt.map(PatientProfile::getAllergies).orElse(null))
                .chronicConditions(profileOpt.map(PatientProfile::getChronicConditions).orElse(null))
                .visits(visits)
                .build();
    }

    @Transactional(readOnly = true)
    public String explainPrescription(Long recordId, String username) {
        User patient = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        aiRateLimiter.checkAndConsume(patient.getId());

        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án"));

        if (!record.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("Bạn chỉ có thể yêu cầu giải thích đơn thuốc của chính mình");
        }

        List<PrescribedMedicine> meds = record.getPrescribedMedicines();
        if (meds == null || meds.isEmpty()) {
            return "Hồ sơ khám này hiện chưa có danh mục thuốc kê đơn từ bác sĩ." + DISCLAIMER;
        }

        if (llmClient.isConfigured()) {
            try {
                StringBuilder prompt = new StringBuilder();
                prompt.append("Hãy giải thích dễ hiểu cách dùng cho đơn thuốc sau (KHÔNG gửi thông tin cá nhân bệnh nhân, bám nguyên văn chỉ dẫn bác sĩ):\n");
                for (PrescribedMedicine pm : meds) {
                    prompt.append(String.format("- Thuốc: %s | Số lượng: %d %s | Chỉ dẫn bác sĩ: %s\n",
                            pm.getMedicine().getName(),
                            pm.getQuantity(),
                            pm.getMedicine().getUnit(),
                            pm.getInstruction() != null ? pm.getInstruction() : "Theo hướng dẫn trực tiếp của bác sĩ"));
                }
                String reply = llmClient.generateReply(PRESCRIPTION_EXPLAIN_SYSTEM_PROMPT, prompt.toString());
                if (reply != null && !reply.isBlank()) {
                    return reply.trim() + DISCLAIMER;
                }
            } catch (Exception ex) {
                log.warn("Prescription explanation LLM call failed ({}), using deterministic fallback.", ex.getMessage());
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("### 💊 Hướng dẫn sử dụng đơn thuốc theo chỉ định bác sĩ\n\n");
        for (int i = 0; i < meds.size(); i++) {
            PrescribedMedicine pm = meds.get(i);
            sb.append(String.format("%d. **%s** — Số lượng: **%d %s**\n",
                    i + 1, pm.getMedicine().getName(), pm.getQuantity(), pm.getMedicine().getUnit()));
            sb.append("   - **Chỉ dẫn của bác sĩ:** ")
                    .append(pm.getInstruction() != null && !pm.getInstruction().isBlank()
                            ? pm.getInstruction()
                            : "Dùng đúng theo hướng dẫn trực tiếp từ bác sĩ khám.")
                    .append("\n");
        }
        sb.append("\n**Lưu ý chung khi dùng thuốc:**\n")
                .append("- Uống thuốc đúng giờ, đúng liều lượng và đủ ngày theo đơn bác sĩ đã ghi.\n")
                .append("- Không tự ý tăng/giảm liều hoặc mua thêm thuốc khác ngoài đơn.\n")
                .append("- Nếu xuất hiện dấu hiệu dị ứng, nổi mẩn, chóng mặt hoặc khó chịu bất thường, ngưng thuốc và liên hệ ngay phòng khám.");
        return sb.toString() + DISCLAIMER;
    }
}
