package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ra.demo.exception.ConflictException;
import ra.demo.model.dto.request.PublicBookingRequest;
import ra.demo.model.dto.response.ProvisionedAccountResponse;
import ra.demo.model.dto.response.PublicAiTriageResponse;
import ra.demo.model.dto.response.PublicBookingResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.*;
import ra.demo.repository.*;
import ra.demo.service.ai.AiRateLimiter;
import ra.demo.service.ai.LlmClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PublicBookingAndPaymentFlowTest {

    @Mock SpecialtyRepository specialtyRepository;
    @Mock DoctorProfileRepository doctorProfileRepository;
    @Mock UserRepository userRepository;
    @Mock AppointmentRepository appointmentRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock PatientProfileRepository patientProfileRepository;
    @Mock PublicClinicService publicClinicService;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock AuditLogService auditLogService;
    @Mock LlmClient llmClient;
    @Mock AiRateLimiter aiRateLimiter;

    @InjectMocks PublicBookingService publicBookingService;

    @Test
    void createPublicBooking_onlineQr_shouldLockDoctorCreateUnpaidInvoiceAndNeverCreateUser() {
        Specialty spec = Specialty.builder().id(1L).code("TIEU_HOA").name("Nội Tiêu Hóa")
                .roomNumber("Phòng 102").consultationFee(220000.0).active(true).build();
        User doctor = User.builder().id(2L).username("doctor2").fullName("BS Đức")
                .role(RoleName.DOCTOR).active(true).build();
        LocalDateTime slot = LocalDate.now().plusDays(1).atTime(9, 0);

        PublicBookingRequest req = new PublicBookingRequest();
        req.setSpecialtyId(1L);
        req.setDoctorId(2L);
        req.setAppointmentTime(slot);
        req.setBookingType(BookingType.ONLINE);
        req.setPaymentMethod(PaymentMethod.QR_TRANSFER);
        req.setFullName("Nguyễn Minh Quân");
        req.setPhone("0912345678");
        req.setCccd("079099001234");
        req.setDateOfBirth(LocalDate.of(1995, 5, 10));
        req.setGender("Nam");
        req.setEmail("quan@example.com");
        req.setSymptoms("Đau vùng thượng vị, ợ chua");

        when(publicClinicService.isValidSlotForDoctor(2L, slot)).thenReturn(true);
        when(specialtyRepository.findById(1L)).thenReturn(Optional.of(spec));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(doctor));
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());
        when(appointmentRepository.existsByDoctorAndAppointmentTimeAndStatusIn(eq(doctor), eq(slot), anyCollection())).thenReturn(false);
        when(appointmentRepository.existsByGuestPhoneAndAppointmentTimeAndStatusIn(eq("0912345678"), eq(slot), anyCollection())).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(100L);
            return a;
        });
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice i = inv.getArgument(0);
            i.setId(200L);
            return i;
        });

        PublicBookingResponse res = publicBookingService.createPublicBooking(req);

        assertEquals(AppointmentStatus.PENDING_PAYMENT, res.getAppointmentStatus());
        assertEquals(InvoiceStatus.UNPAID, res.getInvoiceStatus());
        assertNotNull(res.getPaymentExpiresAt());
        assertNotNull(res.getQrPayload());
        assertNull(res.getProvisionedAccount());
        verify(userRepository).findByIdForUpdate(2L);
        verify(userRepository, never()).save(any());
        verify(patientProfileRepository, never()).save(any());
    }

    @Test
    void createPublicBooking_shouldThrowConflict_whenDoctorSlotAlreadyHeld() {
        Specialty spec = Specialty.builder().id(1L).code("TIEU_HOA").name("Nội Tiêu Hóa")
                .roomNumber("Phòng 102").consultationFee(220000.0).active(true).build();
        User doctor = User.builder().id(2L).username("doctor2").fullName("BS Đức")
                .role(RoleName.DOCTOR).active(true).build();
        LocalDateTime slot = LocalDate.now().plusDays(1).atTime(9, 30);

        PublicBookingRequest req = new PublicBookingRequest();
        req.setSpecialtyId(1L); req.setDoctorId(2L); req.setAppointmentTime(slot);
        req.setBookingType(BookingType.AT_COUNTER); req.setPaymentMethod(PaymentMethod.CASH);
        req.setFullName("Test"); req.setPhone("0912345678"); req.setCccd("079099001234");
        req.setDateOfBirth(LocalDate.of(1995, 5, 10)); req.setGender("Nam"); req.setSymptoms("Ho");

        when(publicClinicService.isValidSlotForDoctor(2L, slot)).thenReturn(true);
        when(specialtyRepository.findById(1L)).thenReturn(Optional.of(spec));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(doctor));
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());
        when(appointmentRepository.existsByDoctorAndAppointmentTimeAndStatusIn(eq(doctor), eq(slot), anyCollection())).thenReturn(true);

        assertThrows(ConflictException.class, () -> publicBookingService.createPublicBooking(req));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void provisioningService_shouldRejectUnpaidInvoiceAndCreateAccountOnlyWhenPaid() {
        PatientAccountProvisioningService provisioningService = new PatientAccountProvisioningService(
                userRepository, patientProfileRepository, appointmentRepository, passwordEncoder, emailService
        );

        Appointment appt = Appointment.builder()
                .id(10L).bookingCode("BK-20261214-ABCD")
                .guestFullName("Trần Minh Tâm").guestPhone("0988777666").guestCccd("079098111222")
                .guestEmail("tam@example.com").build();
        Invoice unpaid = Invoice.builder().id(1L).status(InvoiceStatus.UNPAID).build();

        assertThrows(IllegalStateException.class, () -> provisioningService.provisionForPaidAppointment(appt, unpaid));

        Invoice paid = Invoice.builder().id(1L).status(InvoiceStatus.PAID).build();
        when(patientProfileRepository.findByPhone("0988777666")).thenReturn(Optional.empty());
        when(patientProfileRepository.findByCccd("079098111222")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("0988777666")).thenReturn(Optional.empty());
        when(userRepository.existsByEmail("tam@example.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-pwd");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(55L);
            return u;
        });
        when(patientProfileRepository.save(any(PatientProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        ProvisionedAccountResponse res = provisioningService.provisionForPaidAppointment(appt, paid);

        assertTrue(res.isNewlyCreated());
        assertEquals("0988777666", res.getUsername());
        assertNotNull(res.getTemporaryPassword());
        assertTrue(res.getPatientCode().startsWith("BN-"));
        assertNotNull(appt.getPatient());
    }

    @Test
    void cleanupScheduler_shouldCancelExpiredPendingPaymentWithoutCreatingAccount() {
        UnpaidBookingCleanupScheduler scheduler = new UnpaidBookingCleanupScheduler(appointmentRepository, invoiceRepository);
        Appointment expired = Appointment.builder()
                .id(99L).status(AppointmentStatus.PENDING_PAYMENT)
                .paymentExpiresAt(LocalDateTime.now().minusMinutes(2)).build();
        Invoice unpaidInv = Invoice.builder().id(77L).appointment(expired).status(InvoiceStatus.UNPAID).build();

        when(appointmentRepository.findByStatusAndPaymentExpiresAtBefore(eq(AppointmentStatus.PENDING_PAYMENT), any()))
                .thenReturn(List.of(expired));
        when(invoiceRepository.findByAppointmentIdAndInvoiceType(99L, InvoiceType.CONSULTATION)).thenReturn(Optional.of(unpaidInv));

        int cancelled = scheduler.cancelExpiredUnpaidOnlineBookings();

        assertEquals(1, cancelled);
        assertEquals(AppointmentStatus.EXPIRED_CANCELLED, expired.getStatus());
        assertEquals(InvoiceStatus.CANCELLED, unpaidInv.getStatus());
        verify(userRepository, never()).save(any());
    }

    @Test
    void publicAiTriage_shouldRouteGastroSymptomsAndFlagEmergency() {
        PublicAiTriageService triageService = new PublicAiTriageService(specialtyRepository, llmClient, aiRateLimiter);
        Specialty tieuHoa = Specialty.builder().id(2L).code("TIEU_HOA").name("Nội Tiêu Hóa – Gan Mật")
                .roomNumber("Phòng 102 - Tầng 1").consultationFee(220000.0)
                .commonSymptoms("đau thượng vị, ợ chua").active(true).build();
        when(specialtyRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(tieuHoa));
        when(llmClient.isConfigured()).thenReturn(false);

        PublicAiTriageResponse gastroRes = triageService.triage("Tôi bị đau vùng thượng vị, ợ chua sau ăn 3 ngày nay", "127.0.0.1");
        assertFalse(gastroRes.isEmergency());
        assertNotNull(gastroRes.getRecommendedSpecialty());
        assertEquals("TIEU_HOA", gastroRes.getRecommendedSpecialty().getCode());
        assertTrue(gastroRes.getReply().contains("Nội Tiêu Hóa – Gan Mật"));
        assertTrue(gastroRes.getReply().length() <= 360);

        // If LLM tries to evaluate disease in detail, guard must replace it with strict concise specialty-routing message
        when(llmClient.isConfigured()).thenReturn(true);
        when(llmClient.generateReply(anyString(), anyString()))
                .thenReturn("Có thể bạn bị trào ngược dạ dày thực quản hoặc viêm loét tá tràng. Bạn nên uống thuốc dạ dày trước khi ăn...");
        PublicAiTriageResponse filteredRes = triageService.triage("đau thượng vị ợ chua", "127.0.0.1");
        assertFalse(filteredRes.getReply().toLowerCase().contains("có thể bạn bị"));
        assertTrue(filteredRes.getReply().contains("Nội Tiêu Hóa – Gan Mật"));

        PublicAiTriageResponse emergencyRes = triageService.triage("Tôi bị đau ngực dữ dội và khó thở", "127.0.0.1");
        assertTrue(emergencyRes.isEmergency());
        assertNull(emergencyRes.getRecommendedSpecialty());
        assertTrue(emergencyRes.getReply().contains("115"));
    }
}
