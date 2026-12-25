package ra.demo.mapper;

import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.AuditLogResponse;
import ra.demo.model.dto.response.LabResultResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.ReviewResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.AuditLog;
import ra.demo.model.entity.LabResult;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.Review;
import ra.demo.model.entity.User;

import ra.demo.model.dto.response.PrescribedMedicineResponse;
import ra.demo.model.entity.PrescribedMedicine;
import java.util.stream.Collectors;

public class ResponseMapper {
    public static UserResponse toUser(User u) {
        return UserResponse.builder()
                .id(u.getId())
                .username(u.getUsername())
                .email(u.getEmail())
                .fullName(u.getFullName())
                .phone(u.getPhone())
                .role(u.getRole())
                .active(u.isActive())
                .mustChangePassword(u.isMustChangePassword())
                .build();
    }

    public static AppointmentResponse toAppointment(Appointment a) {
        String patientName = a.getPatient() != null
                ? a.getPatient().getFullName()
                : a.getGuestFullName();
        String patientPhone = a.getPatient() != null
                ? a.getPatient().getPhone()
                : a.getGuestPhone();
        return AppointmentResponse.builder()
                .id(a.getId())
                .bookingCode(a.getBookingCode())
                .patientId(a.getPatient() != null ? a.getPatient().getId() : null)
                .patientName(patientName)
                .patientPhone(patientPhone)
                .doctorId(a.getDoctor() != null ? a.getDoctor().getId() : null)
                .doctorName(a.getDoctor() != null ? a.getDoctor().getFullName() : null)
                .specialtyId(a.getSpecialty() != null ? a.getSpecialty().getId() : null)
                .specialtyName(a.getSpecialty() != null ? a.getSpecialty().getName() : null)
                .roomNumber(a.getSpecialty() != null ? a.getSpecialty().getRoomNumber() : null)
                .appointmentTime(a.getAppointmentTime())
                .status(a.getStatus())
                .bookingType(a.getBookingType())
                .paymentMethod(a.getPaymentMethod())
                .paymentExpiresAt(a.getPaymentExpiresAt())
                .symptomDescription(a.getSymptomDescription())
                .build();
    }

    public static PrescribedMedicineResponse toPrescribedMedicine(PrescribedMedicine pm) {
        if (pm == null) return null;
        return PrescribedMedicineResponse.builder()
                .id(pm.getId())
                .medicineId(pm.getMedicine().getId())
                .medicineName(pm.getMedicine().getName())
                .unit(pm.getMedicine().getUnit())
                .quantity(pm.getQuantity())
                .price(pm.getMedicine().getPrice())
                .instruction(pm.getInstruction())
                .build();
    }

    public static LabResultResponse toLabResult(LabResult lr) {
        if (lr == null) return null;
        return LabResultResponse.builder()
                .id(lr.getId())
                .testName(lr.getTestName())
                .resultValue(lr.getResultValue())
                .unit(lr.getUnit())
                .referenceRange(lr.getReferenceRange())
                .abnormal(lr.isAbnormal())
                .note(lr.getNote())
                .attachmentUrl(lr.getAttachmentUrl())
                .createdAt(lr.getCreatedAt())
                .build();
    }

    public static MedicalRecordResponse toRecord(MedicalRecord r) {
        return MedicalRecordResponse.builder()
                .id(r.getId()).appointmentId(r.getAppointment().getId())
                .patientId(r.getPatient().getId())
                .patientName(r.getPatient().getFullName())
                .doctorId(r.getDoctor().getId())
                .doctorName(r.getDoctor().getFullName())
                .diagnosis(r.getDiagnosis())
                .bloodPressure(r.getBloodPressure())
                .heartRate(r.getHeartRate())
                .temperature(r.getTemperature())
                .spo2(r.getSpo2())
                .weightKg(r.getWeightKg())
                .doctorReview(r.getDoctorReview())
                .doctorAdvice(r.getDoctorAdvice())
                .followUpDate(r.getFollowUpDate())
                .prescriptionCode(r.getPrescriptionCode())
                .medicines(r.getPrescribedMedicines() != null ?
                        r.getPrescribedMedicines().stream()
                                .map(ResponseMapper::toPrescribedMedicine)
                                .collect(Collectors.toList()) : null)
                .labResults(r.getLabResults() != null ?
                        r.getLabResults().stream()
                                .map(ResponseMapper::toLabResult)
                                .collect(Collectors.toList()) : null)
                .symptomDescription(r.getAppointment() != null ? r.getAppointment().getSymptomDescription() : null)
                .fileUrl(r.getFileUrl())
                .createdAt(r.getCreatedAt())
                .build();
    }

    public static ReviewResponse toReview(Review r) {
        return ReviewResponse.builder()
                .id(r.getId())
                .patientId(r.getPatient().getId())
                .patientName(r.getPatient().getFullName())
                .doctorId(r.getDoctor().getId())
                .doctorName(r.getDoctor().getFullName())
                .appointmentId(r.getAppointment().getId())
                .rating(r.getRating())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .build();
    }

    public static AuditLogResponse toAuditLog(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .action(log.getAction())
                .performedBy(log.getPerformedBy())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .detail(log.getDetail())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
