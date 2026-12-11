package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ra.demo.exception.TooManyRequestsException;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.Medicine;
import ra.demo.model.entity.PrescribedMedicine;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.MedicineRepository;
import ra.demo.repository.ReviewRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.ai.AiRateLimiter;
import ra.demo.service.ai.LlmClient;
import ra.demo.service.ai.LlmClientException;
import ra.demo.service.impl.AiAssistantServiceImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceImplTest {

    @Mock LlmClient llmClient;
    @Mock AiRateLimiter aiRateLimiter;
    @Mock UserRepository userRepo;
    @Mock AppointmentRepository appointmentRepo;
    @Mock MedicalRecordRepository medicalRecordRepo;
    @Mock MedicineRepository medicineRepo;
    @Mock ReviewRepository reviewRepo;

    @InjectMocks AiAssistantServiceImpl service;

    @Test
    void chat_shouldNeverSendPiiOrMedicalRecordFreeTextToLlm_whenLlmSucceeds() {
        User patient = User.builder()
                .id(10L).username("patient_secret").email("secret@gmail.com")
                .fullName("Nguyễn Thị Bí Mật").phone("0988777666")
                .role(RoleName.PATIENT).active(true).build();
        User doctor = User.builder()
                .id(20L).username("doctor_real").email("doc@hospital.com")
                .fullName("BS Trần Hoàng Nam").role(RoleName.DOCTOR).active(true).build();
        Appointment appt = Appointment.builder()
                .id(1L).patient(patient).doctor(doctor)
                .appointmentTime(LocalDateTime.of(2026, 12, 10, 9, 0))
                .status(AppointmentStatus.APPROVED)
                .symptomDescription("Triệu chứng riêng tư có SĐT 0912345678").build();
        Medicine med = Medicine.builder().id(5L).name("Klacid 500mg").unit("Viên").quantity(100).price(15000).build();
        MedicalRecord record = MedicalRecord.builder()
                .id(2L).appointment(appt).patient(patient).doctor(doctor)
                .diagnosis("Chẩn đoán riêng tư bệnh nhân CCCD 001099001122")
                .createdAt(LocalDateTime.of(2026, 12, 1, 10, 0)).build();
        record.getPrescribedMedicines().add(PrescribedMedicine.builder()
                .medicalRecord(record).medicine(med).quantity(14).instruction("Ghi chú bác sĩ cho anh Hùng").build());

        when(userRepo.findByUsername("patient_secret")).thenReturn(Optional.of(patient));
        when(llmClient.isConfigured()).thenReturn(true);
        when(appointmentRepo.findByPatientIdOrderByAppointmentTimeDesc(10L)).thenReturn(List.of(appt));
        when(medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(record));
        when(userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR)).thenReturn(List.of(doctor));
        when(llmClient.generateReply(anyString(), anyString()))
                .thenReturn("Bạn có 1 lịch hẹn đã được duyệt vào ngày 10/12/2026.");

        String reply = service.chat("Xem lịch khám của tôi", "patient_secret");

        verify(aiRateLimiter).checkAndConsume(10L);

        ArgumentCaptor<String> sysCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generateReply(sysCaptor.capture(), promptCaptor.capture());

        String sysInstruction = sysCaptor.getValue();
        String sentPrompt = promptCaptor.getValue();

        assertTrue(sysInstruction.contains("chỉ mang tính tham khảo"));
        assertTrue(sysInstruction.contains("115"));
        assertTrue(sysInstruction.contains("KHÔNG chẩn đoán"));

        // Zero PII AND zero free-text clinical notes / patient drugs leaked to external LLM
        assertFalse(sentPrompt.contains("Nguyễn Thị Bí Mật"));
        assertFalse(sentPrompt.contains("patient_secret"));
        assertFalse(sentPrompt.contains("secret@gmail.com"));
        assertFalse(sentPrompt.contains("0988777666"));
        assertFalse(sentPrompt.contains("BS Trần Hoàng Nam"));
        assertFalse(sentPrompt.contains("001099001122"));
        assertFalse(sentPrompt.contains("Chẩn đoán riêng tư"));
        assertFalse(sentPrompt.contains("Klacid 500mg"));
        assertFalse(sentPrompt.contains("anh Hùng"));
        assertFalse(sentPrompt.contains("0912345678"));

        assertTrue(reply.contains("10/12/2026"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
        assertTrue(reply.contains("115"));
    }

    @Test
    void chat_shouldServePatientMedicalRecordsLocallyWithoutCallingLlm() {
        User patient = User.builder()
                .id(10L).username("patient1").email("p1@gmail.com")
                .fullName("Nguyễn Văn A").role(RoleName.PATIENT).active(true).build();
        User doctor = User.builder()
                .id(20L).username("doctor1").email("d1@hospital.com")
                .fullName("BS Phạm Thùy Linh").role(RoleName.DOCTOR).active(true).build();
        MedicalRecord record = MedicalRecord.builder()
                .id(2L).patient(patient).doctor(doctor)
                .diagnosis("Viêm họng nhẹ")
                .createdAt(LocalDateTime.of(2026, 12, 1, 10, 0)).build();

        when(userRepo.findByUsername("patient1")).thenReturn(Optional.of(patient));
        when(medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(record));

        String reply = service.chat("Xem bệnh án của tôi", "patient1");

        verifyNoInteractions(llmClient);
        assertTrue(reply.contains("Viêm họng nhẹ"));
        assertTrue(reply.contains("BS Phạm Thùy Linh"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
    }

    @Test
    void chat_shouldRefuseDiagnosisAndPrescriptionBeforeCallingLlm_evenWhenLlmConfigured() {
        User patient = User.builder()
                .id(11L).username("patient1").email("p1@gmail.com")
                .fullName("Bệnh nhân 1").role(RoleName.PATIENT).active(true).build();

        when(userRepo.findByUsername("patient1")).thenReturn(Optional.of(patient));

        String reply = service.chat("Tôi bị ho sốt thì nên uống thuốc gì?", "patient1");

        verifyNoInteractions(llmClient);
        assertTrue(reply.contains("không thể"));
        assertTrue(reply.toLowerCase().contains("đặt lịch khám"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
    }

    @Test
    void chat_shouldFallbackToSafeRuleBasedWithDbDoctors_whenLlmTimesOutOrFails() {
        User patient = User.builder()
                .id(11L).username("patient1").email("p1@gmail.com")
                .fullName("Bệnh nhân 1").role(RoleName.PATIENT).active(true).build();
        User dbDoctor = User.builder()
                .id(21L).username("dr_linh").email("linh@hospital.com")
                .fullName("BS Phạm Thùy Linh").role(RoleName.DOCTOR).active(true).build();

        when(userRepo.findByUsername("patient1")).thenReturn(Optional.of(patient));
        when(llmClient.isConfigured()).thenReturn(true);
        when(appointmentRepo.findByPatientIdOrderByAppointmentTimeDesc(11L)).thenReturn(List.of());
        when(medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(11L)).thenReturn(List.of());
        when(userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR)).thenReturn(List.of(dbDoctor));
        when(llmClient.generateReply(anyString(), anyString()))
                .thenThrow(new LlmClientException("Gemini API timeout"));

        String reply = service.chat("Cho tôi xem danh sách bác sĩ", "patient1");

        assertTrue(reply.contains("BS Phạm Thùy Linh"));
        assertFalse(reply.contains("BS Nguyễn Văn An"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
    }

    @Test
    void chat_shouldThrowTooManyRequests_whenRateLimitExceeded() {
        User patient = User.builder()
                .id(12L).username("patient2").email("p2@gmail.com")
                .fullName("Bệnh nhân 2").role(RoleName.PATIENT).active(true).build();

        when(userRepo.findByUsername("patient2")).thenReturn(Optional.of(patient));
        doThrow(new TooManyRequestsException("Vượt giới hạn 20 lượt/giờ"))
                .when(aiRateLimiter).checkAndConsume(12L);

        assertThrows(TooManyRequestsException.class, () -> service.chat("Xin chào", "patient2"));
        verifyNoInteractions(llmClient);
    }

    @Test
    void chat_shouldReturnEmergency115WarningImmediately_withoutCallingLlm() {
        User patient = User.builder()
                .id(13L).username("patient3").email("p3@gmail.com")
                .fullName("Bệnh nhân 3").role(RoleName.PATIENT).active(true).build();

        when(userRepo.findByUsername("patient3")).thenReturn(Optional.of(patient));

        String reply = service.chat("Tôi đang bị đau ngực và khó thở dữ dội", "patient3");

        assertTrue(reply.contains("115"));
        assertTrue(reply.toLowerCase().contains("khẩn cấp"));
        verifyNoInteractions(llmClient);
    }

    @Test
    void chat_shouldNotFalsePositiveEmergencyOnSubstringLikeNgatNgay() {
        User patient = User.builder()
                .id(14L).username("patient4").email("p4@gmail.com")
                .fullName("Bệnh nhân 4").role(RoleName.PATIENT).active(true).build();

        when(userRepo.findByUsername("patient4")).thenReturn(Optional.of(patient));
        when(llmClient.isConfigured()).thenReturn(false);

        String reply = service.chat("Phòng khám đẹp ngất ngây luôn, cho tôi hỏi cách đặt lịch", "patient4");

        assertFalse(reply.contains("Cảnh báo tình huống khẩn cấp"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
    }

    @Test
    void chat_shouldRefuseDoctorDiagnosisBeforeCallingLlm() {
        User doctor = User.builder()
                .id(22L).username("doctor1").email("d1@hospital.com")
                .fullName("BS Một").role(RoleName.DOCTOR).active(true).build();

        when(userRepo.findByUsername("doctor1")).thenReturn(Optional.of(doctor));

        String reply = service.chat("Gợi ý đơn thuốc chẩn đoán viêm phế quản", "doctor1");

        verifyNoInteractions(llmClient);
        assertTrue(reply.contains("không"));
        assertFalse(reply.contains("Klacid"));
        assertFalse(reply.contains("Augmentin"));
        assertTrue(reply.toLowerCase().contains("chỉ mang tính tham khảo"));
    }
}
