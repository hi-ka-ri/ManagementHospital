package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import ra.demo.service.EmailService;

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
}
