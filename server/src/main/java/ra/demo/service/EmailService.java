package ra.demo.service;

import java.time.LocalDateTime;

public interface EmailService {
    void sendPasswordResetEmail(String toEmail, String resetToken);

    void sendPatientAccountProvisionedEmail(
            String toEmail,
            String fullName,
            String patientCode,
            String username,
            String rawPassword,
            String bookingCode,
            String specialtyName,
            String roomNumber,
            String doctorName,
            LocalDateTime appointmentTime
    );
}
