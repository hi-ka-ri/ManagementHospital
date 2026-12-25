package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.response.EmailNotificationLogResponse;
import ra.demo.model.dto.response.NotificationResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.EmailDispatchStatus;
import ra.demo.model.enums.EmailNotificationType;
import ra.demo.model.enums.NotificationType;
import ra.demo.repository.EmailNotificationLogRepository;
import ra.demo.repository.NotificationRepository;
import ra.demo.repository.PatientProfileRepository;
import ra.demo.repository.UserRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final NotificationRepository notificationRepository;
    private final EmailNotificationLogRepository emailLogRepository;
    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final EmailService emailService;
    private final SseNotificationHub sseNotificationHub;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl = "http://localhost:5173";

    public SseEmitter subscribeUserStream(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        return sseNotificationHub.subscribe(user.getId());
    }

    /**
     * Persists an in-app notification and immediately pushes it via SSE (< 100ms).
     */
    @Transactional
    public NotificationResponse notifyUser(
            User user,
            NotificationType type,
            String title,
            String message,
            String linkUrl
    ) {
        if (user == null || user.getId() == null) {
            return null;
        }
        Notification saved = notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .message(message)
                .linkUrl(linkUrl)
                .read(false)
                .createdAt(LocalDateTime.now())
                .build());
        NotificationResponse dto = toNotificationResponse(saved);
        sseNotificationHub.pushToUser(user.getId(), dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(String username) {
        User user = requireUser(username);
        return notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toNotificationResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String username) {
        User user = requireUser(username);
        return notificationRepository.countByUserIdAndReadFalse(user.getId());
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, String username) {
        User user = requireUser(username);
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo"));
        if (!n.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("Bạn chỉ có thể đánh dấu thông báo của chính mình");
        }
        n.setRead(true);
        return toNotificationResponse(notificationRepository.save(n));
    }

    @Transactional
    public void markAllAsRead(String username) {
        User user = requireUser(username);
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(user.getId());
        for (Notification n : unread) {
            n.setRead(true);
        }
        notificationRepository.saveAll(unread);
    }

    /**
     * Dispatches an email with strict deduplication via unique dedupKey in email_notification_logs.
     * Never throws to callers so scheduled/clinical transactions remain resilient.
     */
    @Transactional
    public boolean dispatchDedupedEmail(
            String dedupKey,
            User recipient,
            String toEmail,
            EmailNotificationType type,
            String subject,
            String body
    ) {
        if (dedupKey == null || dedupKey.isBlank()) {
            return false;
        }
        if (emailLogRepository.existsByDedupKey(dedupKey)) {
            return false;
        }
        String resolvedEmail = resolveBestEmail(recipient, toEmail);
        if (resolvedEmail == null || resolvedEmail.isBlank()) {
            return false;
        }

        EmailDispatchStatus status;
        String errorMessage = null;
        try {
            boolean actuallySent = emailService.sendNotificationEmail(resolvedEmail, subject, body);
            status = actuallySent ? EmailDispatchStatus.SENT : EmailDispatchStatus.SKIPPED;
            if (!actuallySent) {
                errorMessage = "Chưa cấu hình SMTP thực hoặc địa chỉ .local (đã ghi log kiểm chứng)";
            }
        } catch (Exception ex) {
            status = EmailDispatchStatus.FAILED;
            errorMessage = ex.getMessage() != null && ex.getMessage().length() > 480
                    ? ex.getMessage().substring(0, 480) : ex.getMessage();
            log.warn("Email dispatch failed for dedupKey={} type={}: {}", dedupKey, type, errorMessage);
        }

        emailLogRepository.save(EmailNotificationLog.builder()
                .dedupKey(dedupKey)
                .recipientUser(recipient)
                .recipientEmail(resolvedEmail)
                .notificationType(type)
                .subject(subject)
                .status(status)
                .errorMessage(errorMessage)
                .sentAt(LocalDateTime.now())
                .build());
        return true;
    }

    /**
     * Automatically sends a Medical Record & Prescription summary email to the patient after doctor exam completion.
     */
    @Transactional
    public void sendMedicalRecordSummaryEmail(MedicalRecord record) {
        if (record == null || record.getPatient() == null) return;
        User patient = record.getPatient();
        String toEmail = resolveBestEmail(patient, record.getAppointment() != null ? record.getAppointment().getGuestEmail() : null);
        if (toEmail == null || toEmail.isBlank()) return;

        String baseUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        StringBuilder body = new StringBuilder();
        body.append("Xin chào ").append(patient.getFullName()).append(",\n\n")
                .append("Bác sĩ ").append(record.getDoctor() != null ? record.getDoctor().getFullName() : "")
                .append(" vừa hoàn tất hồ sơ khám bệnh của bạn tại Phòng khám Đa khoa MedCare+.\n\n")
                .append("TÓM TẮT KẾT QUẢ KHÁM:\n")
                .append("- Chẩn đoán: ").append(record.getDiagnosis() != null ? record.getDiagnosis() : "—").append("\n");
        if (record.getDoctorReview() != null && !record.getDoctorReview().isBlank()) {
            body.append("- Nhận xét của bác sĩ: ").append(record.getDoctorReview()).append("\n");
        }
        if (record.getDoctorAdvice() != null && !record.getDoctorAdvice().isBlank()) {
            body.append("- Lời dặn sinh hoạt: ").append(record.getDoctorAdvice()).append("\n");
        }
        if (record.getFollowUpDate() != null) {
            body.append("- Ngày hẹn tái khám: ").append(record.getFollowUpDate().format(DATE_FMT)).append("\n");
        }
        if (record.getPrescribedMedicines() != null && !record.getPrescribedMedicines().isEmpty()) {
            body.append("\nĐƠN THUỐC ĐÃ KÊ");
            if (record.getPrescriptionCode() != null) {
                body.append(" (Mã QR xác thực: ").append(record.getPrescriptionCode()).append(")");
            }
            body.append(":\n");
            for (PrescribedMedicine pm : record.getPrescribedMedicines()) {
                body.append(String.format("  • %s — SL: %d %s | %s\n",
                        pm.getMedicine().getName(), pm.getQuantity(), pm.getMedicine().getUnit(),
                        pm.getInstruction() != null ? pm.getInstruction() : "Theo hướng dẫn bác sĩ"));
            }
        }
        body.append("\nXem đầy đủ chỉ số sinh hiệu, kết quả xét nghiệm và tải đơn thuốc PDF tại:\n")
                .append(baseUrl).append("/patient/portal\n\n")
                .append("Trân trọng,\nPhòng khám Đa khoa MedCare+");

        String dedupKey = "MEDICAL_RECORD:" + record.getId() + ":" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
        dispatchDedupedEmail(
                dedupKey,
                patient,
                toEmail,
                EmailNotificationType.MEDICAL_RECORD_SUMMARY,
                "[MedCare+] Kết quả khám bệnh & Đơn thuốc điện tử",
                body.toString()
        );
    }

    @Transactional
    public void notifyAppointmentStatusChange(Appointment appointment) {
        if (appointment == null || appointment.getPatient() == null) return;
        User patient = appointment.getPatient();
        String timeStr = appointment.getAppointmentTime() != null
                ? appointment.getAppointmentTime().format(DATE_TIME_FMT) : "";
        String doctorName = appointment.getDoctor() != null ? appointment.getDoctor().getFullName() : "bác sĩ";

        NotificationType nType;
        String title;
        String msg;
        switch (appointment.getStatus()) {
            case APPROVED -> {
                nType = NotificationType.APPOINTMENT_APPROVED;
                title = "Lịch khám đã được duyệt";
                msg = "Lịch khám với " + doctorName + " lúc " + timeStr + " đã được duyệt.";
            }
            case CONFIRMED -> {
                nType = NotificationType.APPOINTMENT_CONFIRMED;
                title = "Lịch khám đã được xác nhận";
                msg = "Thanh toán thành công! Lịch khám với " + doctorName + " lúc " + timeStr + " đã được xác nhận.";
            }
            case REJECTED -> {
                nType = NotificationType.APPOINTMENT_REJECTED;
                title = "Lịch khám không được chấp nhận";
                msg = "Lịch khám với " + doctorName + " lúc " + timeStr + " đã bị từ chối. Vui lòng chọn khung giờ khác.";
            }
            case CANCELLED, EXPIRED_CANCELLED -> {
                nType = NotificationType.APPOINTMENT_CANCELLED;
                title = "Lịch khám đã bị hủy";
                msg = "Lịch khám với " + doctorName + " lúc " + timeStr + " đã được chuyển sang trạng thái hủy.";
            }
            default -> {
                return;
            }
        }

        notifyUser(patient, nType, title, msg, "/patient/portal");

        String dedupKey = "APPT_STATUS:" + appointment.getId() + ":" + appointment.getStatus().name();
        dispatchDedupedEmail(
                dedupKey,
                patient,
                appointment.getGuestEmail(),
                EmailNotificationType.APPOINTMENT_STATUS,
                "[MedCare+] " + title,
                "Xin chào " + patient.getFullName() + ",\n\n" + msg
                        + "\n\nBạn có thể xem chi tiết tại Cổng Bệnh nhân MedCare+.\n\nTrân trọng,\nPhòng khám Đa khoa MedCare+"
        );
    }

    @Transactional(readOnly = true)
    public List<EmailNotificationLogResponse> getMyEmailLogs(String username) {
        User user = requireUser(username);
        return emailLogRepository.findTop50ByRecipientUserIdOrderBySentAtDesc(user.getId())
                .stream()
                .map(this::toEmailLogResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<EmailNotificationLogResponse> getAllEmailLogs() {
        return emailLogRepository.findTop100ByOrderBySentAtDesc()
                .stream()
                .map(this::toEmailLogResponse)
                .collect(Collectors.toList());
    }

    public String resolveBestEmail(User user, String fallbackEmail) {
        if (fallbackEmail != null && !fallbackEmail.isBlank() && !fallbackEmail.endsWith(".local")) {
            return fallbackEmail.trim();
        }
        if (user != null) {
            String profileEmail = patientProfileRepository.findByUserId(user.getId())
                    .map(PatientProfile::getEmail)
                    .orElse(null);
            if (profileEmail != null && !profileEmail.isBlank() && !profileEmail.endsWith(".local")) {
                return profileEmail.trim();
            }
            if (user.getEmail() != null && !user.getEmail().isBlank()) {
                return user.getEmail().trim();
            }
        }
        return fallbackEmail;
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    private NotificationResponse toNotificationResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId())
                .type(n.getType())
                .title(n.getTitle())
                .message(n.getMessage())
                .linkUrl(n.getLinkUrl())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private EmailNotificationLogResponse toEmailLogResponse(EmailNotificationLog l) {
        return EmailNotificationLogResponse.builder()
                .id(l.getId())
                .recipientEmail(l.getRecipientEmail())
                .notificationType(l.getNotificationType())
                .subject(l.getSubject())
                .status(l.getStatus())
                .errorMessage(l.getErrorMessage())
                .sentAt(l.getSentAt())
                .build();
    }
}
