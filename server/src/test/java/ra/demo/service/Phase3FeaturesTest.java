package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ra.demo.exception.ApiException;
import ra.demo.model.dto.response.NotificationResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.*;
import ra.demo.repository.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Phase3FeaturesTest {

    @Mock NotificationRepository notificationRepository;
    @Mock EmailNotificationLogRepository emailLogRepository;
    @Mock UserRepository userRepository;
    @Mock PatientProfileRepository patientProfileRepository;
    @Mock EmailService emailService;
    @Mock SseNotificationHub sseNotificationHub;
    @Mock MedicationReminderRepository medicationReminderRepository;
    @Mock MedicalRecordRepository medicalRecordRepository;
    @Mock AppointmentRepository appointmentRepository;

    // ===== F11: DEDUPLICATED EMAIL REMINDERS (24H APPT & CHRONIC MEDICATION) =====

    @Test
    void dispatchDedupedEmail_shouldSendExactlyOnceAndSkipDuplicates() {
        NotificationService service = new NotificationService(
                notificationRepository, emailLogRepository, userRepository,
                patientProfileRepository, emailService, sseNotificationHub
        );
        User patient = User.builder().id(1L).username("0912345678").fullName("Nguyễn Văn A").email("a@example.com").build();

        when(emailLogRepository.existsByDedupKey("APPT_24H:55")).thenReturn(false).thenReturn(true);
        when(emailService.sendNotificationEmail(eq("a@example.com"), anyString(), anyString())).thenReturn(true);

        boolean first = service.dispatchDedupedEmail(
                "APPT_24H:55", patient, "a@example.com",
                EmailNotificationType.APPOINTMENT_REMINDER_24H, "Nhắc lịch", "Nội dung"
        );
        boolean second = service.dispatchDedupedEmail(
                "APPT_24H:55", patient, "a@example.com",
                EmailNotificationType.APPOINTMENT_REMINDER_24H, "Nhắc lịch", "Nội dung"
        );

        assertTrue(first);
        assertFalse(second);
        verify(emailService, times(1)).sendNotificationEmail(eq("a@example.com"), anyString(), anyString());
        verify(emailLogRepository, times(1)).save(any(EmailNotificationLog.class));
    }

    @Test
    void medicationReminder_shouldValidateTimesAndTriggerDueChronicSlot() {
        NotificationService notificationService = new NotificationService(
                notificationRepository, emailLogRepository, userRepository,
                patientProfileRepository, emailService, sseNotificationHub
        );
        MedicationReminderService reminderService = new MedicationReminderService(
                medicationReminderRepository, userRepository, medicalRecordRepository, notificationService
        );
        NotificationEmailScheduler scheduler = new NotificationEmailScheduler(
                appointmentRepository, medicalRecordRepository, medicationReminderRepository,
                notificationService, reminderService
        );

        assertEquals("07:30,19:30", reminderService.validateAndNormalizeTimes("19:30, 07:30, 07:30"));
        assertThrows(ApiException.class, () -> reminderService.validateAndNormalizeTimes("25:99"));

        User patient = User.builder().id(2L).username("patient1").fullName("Trần Bình").email("binh@example.com").build();
        MedicationReminder chronicRem = MedicationReminder.builder()
                .id(10L).patient(patient).medicineName("Amlodipine 5mg")
                .dosageInstruction("Uống 1 viên sáng sau ăn")
                .reminderTimes("07:30,19:30").chronic(true)
                .startDate(LocalDate.now().minusDays(5)).endDate(null).active(true).build();

        LocalDate today = LocalDate.of(2026, 12, 26);
        when(medicationReminderRepository.findActiveRemindersForDate(today)).thenReturn(List.of(chronicRem));
        when(emailLogRepository.existsByDedupKey("MED_REMINDER:10:2026-12-26:07:30")).thenReturn(false);
        when(emailService.sendNotificationEmail(eq("binh@example.com"), contains("Amlodipine 5mg"), anyString())).thenReturn(true);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(99L);
            return n;
        });

        int dispatched = scheduler.sendDueMedicationRemindersAt(today, LocalTime.of(7, 35));
        assertEquals(1, dispatched);
        verify(sseNotificationHub, times(1)).pushToUser(eq(2L), any(NotificationResponse.class));
    }

    // ===== F12: REAL-TIME IN-APP SSE PUSH =====

    @Test
    void notifyUser_shouldPersistNotificationAndPushViaSseImmediately() {
        NotificationService service = new NotificationService(
                notificationRepository, emailLogRepository, userRepository,
                patientProfileRepository, emailService, sseNotificationHub
        );
        User patient = User.builder().id(8L).username("0988777666").fullName("Lê Hoa").build();
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(123L);
            return n;
        });

        NotificationResponse dto = service.notifyUser(
                patient,
                NotificationType.APPOINTMENT_APPROVED,
                "Lịch khám đã được duyệt",
                "Lịch khám ngày mai đã được bác sĩ duyệt.",
                "/patient/portal"
        );

        assertNotNull(dto);
        assertEquals(123L, dto.getId());
        assertFalse(dto.isRead());
        verify(sseNotificationHub, times(1)).pushToUser(eq(8L), argThat(n -> n.getId().equals(123L)));
    }
}
