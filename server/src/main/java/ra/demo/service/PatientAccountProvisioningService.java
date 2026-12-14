package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.model.dto.response.ProvisionedAccountResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.Invoice;
import ra.demo.model.entity.PatientProfile;
import ra.demo.model.entity.User;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.PatientProfileRepository;
import ra.demo.repository.UserRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PatientAccountProvisioningService {

    private static final String PWD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$%";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    /**
     * Strictly provisions or links a ROLE_PATIENT account ONLY when invoice.status == PAID.
     */
    @Transactional
    public ProvisionedAccountResponse provisionForPaidAppointment(Appointment appointment, Invoice invoice) {
        if (invoice == null || invoice.getStatus() != InvoiceStatus.PAID) {
            throw new IllegalStateException("Chỉ được phép cấp tài khoản bệnh nhân khi hóa đơn đã ở trạng thái PAID");
        }

        // Already linked (e.g. idempotent retry or existing authenticated patient)
        if (appointment.getPatient() != null) {
            User existing = appointment.getPatient();
            PatientProfile profile = ensurePatientProfile(existing, appointment);
            return ProvisionedAccountResponse.builder()
                    .newlyCreated(false)
                    .patientCode(profile.getPatientCode())
                    .username(existing.getUsername())
                    .temporaryPassword(null)
                    .message("Lịch khám đã được liên kết với tài khoản bệnh nhân hiện có. Vui lòng đăng nhập bằng tài khoản của bạn.")
                    .build();
        }

        String phone = appointment.getGuestPhone() != null ? appointment.getGuestPhone().trim() : "";
        String cccd = appointment.getGuestCccd() != null ? appointment.getGuestCccd().trim() : "";

        Optional<PatientProfile> existingProfile = Optional.empty();
        if (!phone.isEmpty()) {
            existingProfile = patientProfileRepository.findByPhone(phone);
        }
        if (existingProfile.isEmpty() && !cccd.isEmpty()) {
            existingProfile = patientProfileRepository.findByCccd(cccd);
        }

        Optional<User> existingUser = existingProfile.map(PatientProfile::getUser);
        if (existingUser.isEmpty() && !phone.isEmpty()) {
            existingUser = userRepository.findByUsername(phone);
        }

        // Case 1: Returning patient -> link existing account, do NOT create duplicate
        if (existingUser.isPresent()) {
            User user = existingUser.get();
            PatientProfile profile = existingProfile.orElseGet(() -> ensurePatientProfile(user, appointment));
            appointment.setPatient(user);
            appointmentRepository.save(appointment);

            sendEmailNotification(appointment, profile, user.getUsername(), null);
            log.info("Linked paid appointment bookingCode={} to existing patientCode={}",
                    appointment.getBookingCode(), profile.getPatientCode());

            return ProvisionedAccountResponse.builder()
                    .newlyCreated(false)
                    .patientCode(profile.getPatientCode())
                    .username(user.getUsername())
                    .temporaryPassword(null)
                    .message("Bạn đã có tài khoản bệnh nhân trước đó. Lịch khám mới đã được liên kết — vui lòng đăng nhập bằng tài khoản hiện có.")
                    .build();
        }

        // Case 2: New patient -> generate secure random password, create User + PatientProfile
        String rawPassword = generateSecurePassword(10);
        String resolvedEmail = resolveUniqueEmail(appointment.getGuestEmail(), phone);
        String fullName = appointment.getGuestFullName() != null && !appointment.getGuestFullName().isBlank()
                ? appointment.getGuestFullName().trim()
                : "Bệnh nhân " + phone;

        User newUser = userRepository.save(User.builder()
                .username(phone)
                .email(resolvedEmail)
                .password(passwordEncoder.encode(rawPassword))
                .fullName(fullName)
                .phone(phone)
                .role(RoleName.PATIENT)
                .active(true)
                .mustChangePassword(false)
                .build());

        PatientProfile newProfile = patientProfileRepository.save(PatientProfile.builder()
                .user(newUser)
                .patientCode(generateUniquePatientCode())
                .fullName(fullName)
                .phone(phone)
                .cccd(cccd.isEmpty() ? null : cccd)
                .dateOfBirth(appointment.getGuestDateOfBirth())
                .gender(appointment.getGuestGender())
                .email(appointment.getGuestEmail() != null && !appointment.getGuestEmail().isBlank()
                        ? appointment.getGuestEmail().trim() : null)
                .createdAt(LocalDateTime.now())
                .build());

        appointment.setPatient(newUser);
        appointmentRepository.save(appointment);

        sendEmailNotification(appointment, newProfile, newUser.getUsername(), rawPassword);
        log.info("Provisioned new patient account patientCode={} for paid bookingCode={}",
                newProfile.getPatientCode(), appointment.getBookingCode());

        return ProvisionedAccountResponse.builder()
                .newlyCreated(true)
                .patientCode(newProfile.getPatientCode())
                .username(newUser.getUsername())
                .temporaryPassword(rawPassword)
                .message("Tài khoản Hồ sơ Bệnh nhân đã được khởi tạo và kích hoạt thành công! Vui lòng lưu lại thông tin đăng nhập bên dưới.")
                .build();
    }

    private PatientProfile ensurePatientProfile(User user, Appointment appointment) {
        return patientProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> patientProfileRepository.save(PatientProfile.builder()
                        .user(user)
                        .patientCode(generateUniquePatientCode())
                        .fullName(user.getFullName())
                        .phone(user.getPhone() != null ? user.getPhone() : appointment.getGuestPhone())
                        .cccd(appointment.getGuestCccd())
                        .dateOfBirth(appointment.getGuestDateOfBirth())
                        .gender(appointment.getGuestGender())
                        .email(user.getEmail())
                        .createdAt(LocalDateTime.now())
                        .build()));
    }

    private void sendEmailNotification(Appointment appointment, PatientProfile profile, String username, String rawPassword) {
        String targetEmail = appointment.getGuestEmail();
        if (targetEmail == null || targetEmail.isBlank()) {
            targetEmail = profile.getEmail();
        }
        String specialtyName = appointment.getSpecialty() != null ? appointment.getSpecialty().getName() : "";
        String roomNumber = appointment.getSpecialty() != null ? appointment.getSpecialty().getRoomNumber() : "";
        String doctorName = appointment.getDoctor() != null ? appointment.getDoctor().getFullName() : "";
        emailService.sendPatientAccountProvisionedEmail(
                targetEmail,
                profile.getFullName(),
                profile.getPatientCode(),
                username,
                rawPassword,
                appointment.getBookingCode(),
                specialtyName,
                roomNumber,
                doctorName,
                appointment.getAppointmentTime()
        );
    }

    private String resolveUniqueEmail(String guestEmail, String phone) {
        if (guestEmail != null && !guestEmail.isBlank()) {
            String trimmed = guestEmail.trim();
            if (!userRepository.existsByEmail(trimmed)) {
                return trimmed;
            }
        }
        String candidate = phone + "@patient.medcare.local";
        int suffix = 1;
        while (userRepository.existsByEmail(candidate)) {
            candidate = phone + "_" + (suffix++) + "@patient.medcare.local";
        }
        return candidate;
    }

    private String generateUniquePatientCode() {
        int year = Year.now().getValue();
        for (int i = 0; i < 20; i++) {
            int num = 10000 + SECURE_RANDOM.nextInt(90000);
            String code = "BN-" + year + "-" + num;
            if (!patientProfileRepository.existsByPatientCode(code)) {
                return code;
            }
        }
        return "BN-" + year + "-" + (System.currentTimeMillis() % 100000);
    }

    private String generateSecurePassword(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(PWD_CHARS.charAt(SECURE_RANDOM.nextInt(PWD_CHARS.length())));
        }
        return sb.toString();
    }
}
