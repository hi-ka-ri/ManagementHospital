package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import ra.demo.service.EmailService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${app.mail.from:no-reply@hospital.local}")
    private String fromAddress;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetToken) {
        if (mailUsername == null || mailUsername.isBlank()) {
            log.warn("SMTP credentials are not configured; skipping password reset email dispatch.");
            return;
        }

        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String resetLink = baseUrl + "/reset-password?token=" + resetToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject("[MedCare+] Yêu cầu đặt lại mật khẩu");
        message.setText(
                "Xin chào,\n\n"
                        + "Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn tại hệ thống Quản lý Bệnh viện MedCare+.\n\n"
                        + "Nhấn vào liên kết sau để đặt lại mật khẩu (có hiệu lực trong 30 phút và chỉ dùng một lần):\n"
                        + resetLink + "\n\n"
                        + "Hoặc nhập mã xác nhận sau tại trang Đặt lại mật khẩu:\n"
                        + resetToken + "\n\n"
                        + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.\n\n"
                        + "Trân trọng,\n"
                        + "Hệ thống Quản lý Bệnh viện MedCare+"
        );

        mailSender.send(message);
        log.info("Dispatched password reset email successfully.");
    }

    @Override
    public void sendPatientAccountProvisionedEmail(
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
    ) {
        if (toEmail == null || toEmail.isBlank() || toEmail.endsWith(".local")) {
            return;
        }
        if (mailUsername == null || mailUsername.isBlank()) {
            log.info("SMTP not configured; skipping patient account provisioning email for patientCode={}", patientCode);
            return;
        }
        try {
            String baseUrl = frontendUrl.endsWith("/")
                    ? frontendUrl.substring(0, frontendUrl.length() - 1)
                    : frontendUrl;
            String formattedTime = appointmentTime != null
                    ? appointmentTime.format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"))
                    : "";

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(toEmail);
            message.setSubject("[MedCare+] Xác nhận thanh toán & Tài khoản Hồ sơ Bệnh nhân");
            StringBuilder body = new StringBuilder();
            body.append("Xin chào ").append(fullName).append(",\n\n")
                    .append("Cảm ơn bạn đã hoàn tất thanh toán lịch khám tại Phòng khám Đa khoa MedCare+.\n\n")
                    .append("THÔNG TIN PHIẾU KHÁM:\n")
                    .append("- Mã đặt lịch: ").append(bookingCode).append("\n")
                    .append("- Chuyên khoa: ").append(specialtyName != null ? specialtyName : "").append("\n")
                    .append("- Phòng khám: ").append(roomNumber != null ? roomNumber : "").append("\n")
                    .append("- Bác sĩ: ").append(doctorName != null ? doctorName : "").append("\n")
                    .append("- Thời gian khám: ").append(formattedTime).append("\n\n")
                    .append("THÔNG TIN TÀI KHOẢN CỔNG BỆNH NHÂN:\n")
                    .append("- Mã bệnh nhân: ").append(patientCode).append("\n")
                    .append("- Tên đăng nhập (SĐT): ").append(username).append("\n");
            if (rawPassword != null && !rawPassword.isBlank()) {
                body.append("- Mật khẩu đăng nhập: ").append(rawPassword).append("\n");
            } else {
                body.append("- Mật khẩu: Sử dụng mật khẩu tài khoản hiện có của bạn.\n");
            }
            body.append("- Đăng nhập tại: ").append(baseUrl).append("/login\n\n")
                    .append("Vui lòng đổi mật khẩu sau lần đăng nhập đầu tiên để bảo mật thông tin sức khỏe.\n\n")
                    .append("Trân trọng,\nPhòng khám Đa khoa MedCare+");

            message.setText(body.toString());
            mailSender.send(message);
            log.info("Dispatched patient provisioning email for patientCode={}", patientCode);
        } catch (Exception ex) {
            log.warn("Failed to dispatch patient provisioning email for patientCode={}: {}", patientCode, ex.getMessage());
        }
    }

    @Override
    public boolean sendNotificationEmail(String toEmail, String subject, String body) {
        if (toEmail == null || toEmail.isBlank() || toEmail.endsWith(".local")) {
            return false;
        }
        if (mailUsername == null || mailUsername.isBlank()) {
            log.info("[DEV EMAIL PREVIEW] To={} | Subject={} (SMTP chưa cấu hình)", toEmail, subject);
            return false;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
        log.info("Dispatched notification email subject='{}' to={}", subject, toEmail);
        return true;
    }
}
