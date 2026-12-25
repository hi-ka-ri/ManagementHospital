package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.DoctorExamRequest;
import ra.demo.model.dto.request.LabResultRequest;
import ra.demo.model.dto.request.PrescribedMedicineRequest;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.DoctorExamContextResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.repository.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DoctorExamService {

    private static final List<AppointmentStatus> DOCTOR_EXAM_STATUSES = List.of(
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.IN_EXAMINATION,
            AppointmentStatus.APPROVED,
            AppointmentStatus.COMPLETED
    );

    private static final Pattern BP_PATTERN = Pattern.compile("^\\s*(\\d{2,3})\\s*/\\s*(\\d{2,3})(?:\\s*mmhg)?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter RX_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String RX_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicineRepository medicineRepository;
    private final InventoryService inventoryService;
    private final PaymentService paymentService;
    private final CloudStorageService cloudStorageService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final MedicationReminderService medicationReminderService;

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getExamAppointments(String doctorUsername) {
        User doctor = userRepository.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));
        return appointmentRepository
                .findByDoctorIdAndStatusInOrderByAppointmentTimeAsc(doctor.getId(), DOCTOR_EXAM_STATUSES)
                .stream()
                .map(ResponseMapper::toAppointment)
                .collect(Collectors.toList());
    }

    /**
     * Loads full clinical context for an appointment: patient administrative + allergies/chronic conditions,
     * existing exam record (for editing), and chronological EMR visit timeline (newest first).
     */
    @Transactional(readOnly = true)
    public DoctorExamContextResponse getExaminationContext(Long appointmentId, String doctorUsername) {
        User doctor = userRepository.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        if (!appointment.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Bác sĩ chỉ được xem hồ sơ khám của lịch hẹn phụ trách");
        }
        if (appointment.getPatient() == null) {
            throw new ApiException("Lịch khám chưa được thanh toán nên bệnh nhân chưa có hồ sơ tài khoản");
        }

        User patient = appointment.getPatient();
        Optional<PatientProfile> profileOpt = patientProfileRepository.findByUserId(patient.getId());
        MedicalRecordResponse currentRecord = medicalRecordRepository.findByAppointmentId(appointmentId)
                .map(ResponseMapper::toRecord)
                .orElse(null);

        List<MedicalRecordResponse> timeline = medicalRecordRepository
                .findByPatientIdOrderByCreatedAtDesc(patient.getId())
                .stream()
                .map(ResponseMapper::toRecord)
                .collect(Collectors.toList());

        return DoctorExamContextResponse.builder()
                .appointmentId(appointment.getId())
                .bookingCode(appointment.getBookingCode())
                .patientId(patient.getId())
                .patientCode(profileOpt.map(PatientProfile::getPatientCode).orElse("BN-" + patient.getId()))
                .patientName(profileOpt.map(PatientProfile::getFullName).orElse(patient.getFullName()))
                .phone(profileOpt.map(PatientProfile::getPhone).orElse(patient.getPhone()))
                .dateOfBirth(profileOpt.map(PatientProfile::getDateOfBirth).orElse(appointment.getGuestDateOfBirth()))
                .gender(profileOpt.map(PatientProfile::getGender).orElse(appointment.getGuestGender()))
                .allergies(profileOpt.map(PatientProfile::getAllergies).orElse(null))
                .chronicConditions(profileOpt.map(PatientProfile::getChronicConditions).orElse(null))
                .currentSymptoms(appointment.getSymptomDescription())
                .currentRecord(currentRecord)
                .timeline(timeline)
                .build();
    }

    /**
     * Doctor records clinical vitals (with strict blood pressure validation), diagnosis, detailed doctor_review,
     * advice, follow-up date, structured lab results, patient allergies/chronic conditions, and prescribed medicines.
     */
    @Transactional
    public MedicalRecordResponse saveExaminationResult(Long appointmentId, DoctorExamRequest req, String doctorUsername) {
        User doctor = userRepository.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        if (!appointment.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Bác sĩ chỉ được nhập kết quả khám cho lịch hẹn của chính mình");
        }

        if (appointment.getPatient() == null) {
            throw new ApiException("Lịch khám chưa được thanh toán nên bệnh nhân chưa có hồ sơ tài khoản");
        }

        if (appointment.getStatus() != AppointmentStatus.CONFIRMED
                && appointment.getStatus() != AppointmentStatus.APPROVED
                && appointment.getStatus() != AppointmentStatus.IN_EXAMINATION
                && appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new ApiException("Chỉ có thể nhập kết quả khám cho lịch hẹn đã xác nhận thanh toán (CONFIRMED/APPROVED)");
        }

        String normalizedBp = validateAndNormalizeBloodPressure(req.getBloodPressure());

        Optional<MedicalRecord> existingOpt = medicalRecordRepository.findByAppointmentId(appointmentId);
        MedicalRecord record;
        if (existingOpt.isPresent()) {
            record = existingOpt.get();
            for (PrescribedMedicine oldPm : record.getPrescribedMedicines()) {
                inventoryService.returnStockFromPrescription(
                        oldPm.getMedicine(), oldPm.getQuantity(), "MEDICAL_RECORD", record.getId(), doctor.getUsername()
                );
            }
            record.getPrescribedMedicines().clear();
            record.getLabResults().clear();
        } else {
            record = MedicalRecord.builder()
                    .appointment(appointment)
                    .doctor(doctor)
                    .patient(appointment.getPatient())
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        record.setDiagnosis(req.getDiagnosis().trim());
        record.setBloodPressure(normalizedBp);
        record.setHeartRate(req.getHeartRate());
        record.setTemperature(req.getTemperature());
        record.setSpo2(req.getSpo2());
        record.setWeightKg(req.getWeightKg());
        record.setDoctorReview(req.getDoctorReview().trim());
        record.setDoctorAdvice(req.getDoctorAdvice() != null && !req.getDoctorAdvice().isBlank() ? req.getDoctorAdvice().trim() : null);
        record.setFollowUpDate(req.getFollowUpDate());
        if (req.getFileUrl() != null && !req.getFileUrl().isBlank()) {
            record.setFileUrl(req.getFileUrl().trim());
        }

        if (req.getMedicines() != null && !req.getMedicines().isEmpty()) {
            for (PrescribedMedicineRequest medReq : req.getMedicines()) {
                Medicine medicine = medicineRepository.findById(medReq.getMedicineId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thuốc với ID: " + medReq.getMedicineId()));
                inventoryService.deductStockFefo(
                        medicine, medReq.getQuantity(), "APPOINTMENT", appointmentId, doctor.getUsername()
                );

                record.getPrescribedMedicines().add(PrescribedMedicine.builder()
                        .medicalRecord(record)
                        .medicine(medicine)
                        .quantity(medReq.getQuantity())
                        .instruction(medReq.getInstruction())
                        .build());
            }
            if (record.getPrescriptionCode() == null || record.getPrescriptionCode().isBlank()) {
                record.setPrescriptionCode(generateUniquePrescriptionCode());
            }
        }

        if (req.getLabResults() != null && !req.getLabResults().isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            for (LabResultRequest labReq : req.getLabResults()) {
                if (labReq.getTestName() == null || labReq.getTestName().isBlank()
                        || labReq.getResultValue() == null || labReq.getResultValue().isBlank()) {
                    continue;
                }
                record.getLabResults().add(LabResult.builder()
                        .medicalRecord(record)
                        .testName(labReq.getTestName().trim())
                        .resultValue(labReq.getResultValue().trim())
                        .unit(trimOrNull(labReq.getUnit()))
                        .referenceRange(trimOrNull(labReq.getReferenceRange()))
                        .abnormal(labReq.isAbnormal())
                        .note(trimOrNull(labReq.getNote()))
                        .attachmentUrl(trimOrNull(labReq.getAttachmentUrl()))
                        .createdAt(now)
                        .build());
            }
        }

        // Update patient's allergies & chronic conditions on PatientProfile if supplied
        if (req.getAllergies() != null || req.getChronicConditions() != null) {
            patientProfileRepository.findByUserId(appointment.getPatient().getId()).ifPresent(profile -> {
                if (req.getAllergies() != null) {
                    profile.setAllergies(trimOrNull(req.getAllergies()));
                }
                if (req.getChronicConditions() != null) {
                    profile.setChronicConditions(trimOrNull(req.getChronicConditions()));
                }
                patientProfileRepository.save(profile);
            });
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(appointment);

        MedicalRecord saved = medicalRecordRepository.save(record);

        // Automatically generate/update MEDICINE invoice for prescribed medicines
        Invoice medInvoice = paymentService.createOrUpdateMedicineInvoice(saved);

        // Auto-create daily medication reminders (e.g. for chronic disease patients) if requested by doctor
        if (req.isAutoCreateMedicationReminders() && medicationReminderService != null) {
            medicationReminderService.createRemindersFromPrescription(
                    saved,
                    req.getMedicationReminderTimes(),
                    req.isChronicMedicationSchedule(),
                    doctor.getUsername()
            );
        }

        // Send Medical Record summary email & push instant In-app SSE notification (< 2s)
        if (notificationService != null) {
            notificationService.sendMedicalRecordSummaryEmail(saved);
            notificationService.notifyUser(
                    saved.getPatient(),
                    ra.demo.model.enums.NotificationType.MEDICAL_RECORD_READY,
                    "Đã có kết quả khám & nhận xét của bác sĩ",
                    "Bác sĩ " + doctor.getFullName() + " vừa hoàn tất hồ sơ khám bệnh (Chẩn đoán: " + saved.getDiagnosis() + ").",
                    "/patient/portal"
            );
            if (medInvoice != null && medInvoice.getStatus() == ra.demo.model.enums.InvoiceStatus.UNPAID) {
                notificationService.notifyUser(
                        saved.getPatient(),
                        ra.demo.model.enums.NotificationType.MEDICINE_INVOICE_READY,
                        "Đã xuất hóa đơn tiền thuốc " + medInvoice.getInvoiceCode(),
                        "Hóa đơn tiền thuốc kê đơn (" + Math.round(medInvoice.getAmount()) + " VNĐ) đã sẵn sàng thanh toán.",
                        "/booking/" + medInvoice.getInvoiceCode()
                );
            }
        }

        auditLogService.log(
                "SAVE_EXAMINATION_RESULT",
                doctor.getUsername(),
                "MedicalRecord",
                saved.getId(),
                "Bác sĩ lưu sinh hiệu, xét nghiệm, nhận xét lâm sàng và đơn thuốc cho lịch khám #" + appointmentId
        );

        return ResponseMapper.toRecord(saved);
    }

    public String uploadLabAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("Vui lòng chọn tệp kết quả xét nghiệm (ảnh hoặc PDF)");
        }
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new ApiException("Tệp đính kèm vượt quá giới hạn 10MB");
        }
        String ct = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase();
        if (!(ct.contains("pdf") || ct.contains("image") || ct.contains("octet-stream"))) {
            throw new ApiException("Chỉ cho phép tải lên tệp ảnh hoặc PDF");
        }
        return cloudStorageService.uploadMedicalRecord(file);
    }

    /**
     * Validates systolic/diastolic blood pressure range (70–250 / 40–150 mmHg, systolic > diastolic).
     */
    public String validateAndNormalizeBloodPressure(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Matcher m = BP_PATTERN.matcher(raw);
        if (!m.matches()) {
            throw new ApiException("Huyết áp phải đúng định dạng Tâm thu/Tâm trương (ví dụ: 120/80 hoặc 120/80 mmHg)");
        }
        int systolic = Integer.parseInt(m.group(1));
        int diastolic = Integer.parseInt(m.group(2));
        if (systolic < 70 || systolic > 250 || diastolic < 40 || diastolic > 150) {
            throw new ApiException("Chỉ số huyết áp ngoài khoảng hợp lệ (Tâm thu: 70–250, Tâm trương: 40–150 mmHg)");
        }
        if (systolic <= diastolic) {
            throw new ApiException("Huyết áp tâm thu phải lớn hơn huyết áp tâm trương");
        }
        return systolic + "/" + diastolic + " mmHg";
    }

    public String generateUniquePrescriptionCode() {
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

    private String trimOrNull(String val) {
        return (val != null && !val.isBlank()) ? val.trim() : null;
    }
}
