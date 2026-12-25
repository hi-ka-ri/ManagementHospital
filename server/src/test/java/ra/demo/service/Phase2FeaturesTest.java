package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.request.DoctorExamRequest;
import ra.demo.model.dto.request.LabResultRequest;
import ra.demo.model.dto.request.PrescribedMedicineRequest;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.PrescriptionVerificationResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Phase2FeaturesTest {

    @Mock AppointmentRepository appointmentRepository;
    @Mock UserRepository userRepository;
    @Mock PatientProfileRepository patientProfileRepository;
    @Mock MedicalRecordRepository medicalRecordRepository;
    @Mock MedicineRepository medicineRepository;
    @Mock DoctorProfileRepository doctorProfileRepository;
    @Mock InventoryService inventoryService;
    @Mock PaymentService paymentService;
    @Mock CloudStorageService cloudStorageService;
    @Mock AuditLogService auditLogService;

    // ===== F09: STRICT BLOOD PRESSURE, LAB RESULTS, ALLERGIES & RX CODE =====

    @Test
    void bloodPressureValidation_shouldNormalizeValidAndRejectInvalidValues() {
        DoctorExamService service = new DoctorExamService(
                appointmentRepository, userRepository, patientProfileRepository,
                medicalRecordRepository, medicineRepository, inventoryService,
                paymentService, cloudStorageService, auditLogService, null, null
        );

        assertEquals("120/80 mmHg", service.validateAndNormalizeBloodPressure("120/80"));
        assertEquals("135/85 mmHg", service.validateAndNormalizeBloodPressure("135 / 85 mmHg"));
        assertNull(service.validateAndNormalizeBloodPressure("   "));

        assertThrows(ApiException.class, () -> service.validateAndNormalizeBloodPressure("abc"));
        assertThrows(ApiException.class, () -> service.validateAndNormalizeBloodPressure("80/120")); // systolic <= diastolic
        assertThrows(ApiException.class, () -> service.validateAndNormalizeBloodPressure("300/80")); // out of range
        assertThrows(ApiException.class, () -> service.validateAndNormalizeBloodPressure("120/20")); // diastolic too low
    }

    @Test
    void saveExaminationResult_shouldSaveLabResultsUpdateAllergiesAndGenerateRxCode() {
        DoctorExamService service = new DoctorExamService(
                appointmentRepository, userRepository, patientProfileRepository,
                medicalRecordRepository, medicineRepository, inventoryService,
                paymentService, cloudStorageService, auditLogService, null, null
        );

        User doctor = User.builder().id(2L).username("doctor1").fullName("BS An").role(RoleName.DOCTOR).build();
        User patient = User.builder().id(3L).username("0912345678").fullName("Nguyễn Văn Bình").role(RoleName.PATIENT).build();
        Appointment appt = Appointment.builder().id(50L).doctor(doctor).patient(patient).status(AppointmentStatus.CONFIRMED).build();
        PatientProfile profile = PatientProfile.builder().id(1L).user(patient).patientCode("BN-2026-00001")
                .fullName("Nguyễn Văn Bình").phone("0912345678").createdAt(LocalDateTime.now()).build();
        Medicine med = Medicine.builder().id(9L).name("Paracetamol 500mg").unit("Viên").price(2000).quantity(100).build();

        DoctorExamRequest req = new DoctorExamRequest();
        req.setDiagnosis("Viêm họng cấp");
        req.setBloodPressure("120/80");
        req.setHeartRate(80);
        req.setTemperature(37.5);
        req.setSpo2(99);
        req.setWeightKg(65.0);
        req.setDoctorReview("Họng đỏ sung huyết nhẹ, không có giả mạc.");
        req.setAllergies("Dị ứng Aspirin");
        req.setChronicConditions("Tăng huyết áp nhẹ");
        req.setLabResults(List.of(LabResultRequest.builder()
                .testName("WBC").resultValue("11.2").unit("G/L").referenceRange("4.0 - 10.0").abnormal(true).build()));
        PrescribedMedicineRequest pmReq = new PrescribedMedicineRequest();
        pmReq.setMedicineId(9L);
        pmReq.setQuantity(10);
        pmReq.setInstruction("Uống 1 viên khi sốt > 38.5°C");
        req.setMedicines(List.of(pmReq));

        when(userRepository.findByUsername("doctor1")).thenReturn(Optional.of(doctor));
        when(appointmentRepository.findById(50L)).thenReturn(Optional.of(appt));
        when(medicalRecordRepository.findByAppointmentId(50L)).thenReturn(Optional.empty());
        when(medicineRepository.findById(9L)).thenReturn(Optional.of(med));
        when(medicalRecordRepository.existsByPrescriptionCode(anyString())).thenReturn(false);
        when(patientProfileRepository.findByUserId(3L)).thenReturn(Optional.of(profile));
        when(medicalRecordRepository.save(any(MedicalRecord.class))).thenAnswer(inv -> {
            MedicalRecord r = inv.getArgument(0);
            r.setId(77L);
            return r;
        });

        MedicalRecordResponse saved = service.saveExaminationResult(50L, req, "doctor1");

        assertEquals("120/80 mmHg", saved.getBloodPressure());
        assertNotNull(saved.getPrescriptionCode());
        assertTrue(saved.getPrescriptionCode().startsWith("RX-"));
        assertEquals(1, saved.getLabResults().size());
        assertTrue(saved.getLabResults().get(0).isAbnormal());
        assertEquals("Dị ứng Aspirin", profile.getAllergies());
        assertEquals("Tăng huyết áp nhẹ", profile.getChronicConditions());
        verify(inventoryService).deductStockFefo(eq(med), eq(10), eq("APPOINTMENT"), eq(50L), eq("doctor1"));
        verify(paymentService).createOrUpdateMedicineInvoice(any(MedicalRecord.class));
    }

    // ===== F10: PRESCRIPTION PDF WITH EMBEDDED QR & PRIVACY-SAFE VERIFICATION =====

    @Test
    void pdfPrescriptionService_shouldGenerateQrPdfAndMaskSensitiveDataOnPublicVerify() {
        PdfPrescriptionService pdfService = new PdfPrescriptionService(
                medicalRecordRepository, patientProfileRepository, doctorProfileRepository
        );

        User doctor = User.builder().id(2L).username("doctor1").fullName("BS Nguyễn Văn An").build();
        User patient = User.builder().id(3L).username("0912345678").fullName("Trần Thị Hồng Nhung").phone("0912345678").build();
        Specialty spec = Specialty.builder().id(1L).name("Tai – Mũi – Họng").build();
        Appointment appt = Appointment.builder().id(10L).doctor(doctor).patient(patient).specialty(spec).build();
        Medicine med = Medicine.builder().id(1L).name("Augmentin 1g").unit("Viên").price(25000).build();
        MedicalRecord record = MedicalRecord.builder()
                .id(88L).appointment(appt).doctor(doctor).patient(patient)
                .diagnosis("Viêm xoang sàng cấp")
                .doctorAdvice("Uống đủ nước, tái khám đúng hẹn")
                .followUpDate(LocalDate.now().plusDays(7))
                .prescriptionCode("RX-20261224-QR999")
                .createdAt(LocalDateTime.now())
                .prescribedMedicines(List.of(
                        PrescribedMedicine.builder().medicine(med).quantity(14).instruction("Sáng 1 viên, tối 1 viên sau ăn").build()
                ))
                .build();
        PatientProfile profile = PatientProfile.builder()
                .id(1L).user(patient).patientCode("BN-2026-00088")
                .fullName("Trần Thị Hồng Nhung").phone("0912345678").cccd("079095001234")
                .allergies("Dị ứng hải sản").dateOfBirth(LocalDate.of(1995, 4, 20)).gender("Nữ").build();

        when(medicalRecordRepository.findById(88L)).thenReturn(Optional.of(record));
        when(patientProfileRepository.findByUserId(3L)).thenReturn(Optional.of(profile));
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());

        // Owner can download PDF with embedded QR
        byte[] pdfBytes = pdfService.generatePrescriptionPdf(88L, "0912345678");
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 2000);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));

        // Another patient is forbidden
        assertThrows(ForbiddenException.class, () -> pdfService.generatePrescriptionPdf(88L, "0999888777"));

        // Public verification masks patient name and exposes zero sensitive PII
        when(medicalRecordRepository.findByPrescriptionCode("RX-20261224-QR999")).thenReturn(Optional.of(record));
        PrescriptionVerificationResponse verified = pdfService.verifyPrescriptionCode("RX-20261224-QR999");
        assertTrue(verified.isValid());
        assertEquals("RX-20261224-QR999", verified.getPrescriptionCode());
        assertEquals("Trần T*** H*** Nhung", verified.getMaskedPatientName());
        assertEquals(1, verified.getMedicines().size());
        assertEquals("Augmentin 1g", verified.getMedicines().get(0).getMedicineName());
    }
}
