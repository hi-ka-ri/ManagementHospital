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

    /**
     * Dispatches a general notification/reminder email.
     * Returns true when actually sent via SMTP, false when skipped (e.g., SMTP unconfigured in dev).
     */
    boolean sendNotificationEmail(String toEmail, String subject, String body);
}
