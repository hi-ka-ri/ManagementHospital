package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.DoctorExamRequest;
import ra.demo.model.dto.request.PrescribedMedicineRequest;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.repository.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicineRepository medicineRepository;
    private final InventoryService inventoryService;
    private final PaymentService paymentService;
    private final AuditLogService auditLogService;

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
     * Doctor records clinical vitals, diagnosis, detailed doctor_review, advice, follow-up date,
     * and prescribed medicines for a CONFIRMED / APPROVED / IN_EXAMINATION appointment.
     * Immediately visible in the Patient Portal once saved.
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

        Optional<MedicalRecord> existingOpt = medicalRecordRepository.findByAppointmentId(appointmentId);
        MedicalRecord record;
        if (existingOpt.isPresent()) {
            record = existingOpt.get();
            // Return old stock via InventoryService before applying updated FEFO prescription
            for (PrescribedMedicine oldPm : record.getPrescribedMedicines()) {
                inventoryService.returnStockFromPrescription(
                        oldPm.getMedicine(), oldPm.getQuantity(), "MEDICAL_RECORD", record.getId(), doctor.getUsername()
                );
            }
            record.getPrescribedMedicines().clear();
        } else {
            record = MedicalRecord.builder()
                    .appointment(appointment)
                    .doctor(doctor)
                    .patient(appointment.getPatient())
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        record.setDiagnosis(req.getDiagnosis().trim());
        record.setBloodPressure(req.getBloodPressure() != null && !req.getBloodPressure().isBlank() ? req.getBloodPressure().trim() : null);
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
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(appointment);

        MedicalRecord saved = medicalRecordRepository.save(record);

        // Automatically generate/update MEDICINE invoice for prescribed medicines
        paymentService.createOrUpdateMedicineInvoice(saved);

        auditLogService.log(
                "SAVE_EXAMINATION_RESULT",
                doctor.getUsername(),
                "MedicalRecord",
                saved.getId(),
                "Bác sĩ lưu sinh hiệu, nhận xét lâm sàng và đơn thuốc cho lịch khám #" + appointmentId
        );

        return ResponseMapper.toRecord(saved);
    }
}
