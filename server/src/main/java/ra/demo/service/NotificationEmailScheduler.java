package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.MedicationReminder;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.EmailNotificationType;
import ra.demo.model.enums.NotificationType;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.MedicationReminderRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEmailScheduler {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<AppointmentStatus> REMINDABLE_STATUSES = List.of(
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.APPROVED
    );

    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicationReminderRepository medicationReminderRepository;
    private final NotificationService notificationService;
    private final MedicationReminderService medicationReminderService;

    /**
     * Runs every 15 minutes: sends exactly 1 reminder email + In-app SSE notification
     * 24 hours before confirmed/approved appointments (deduplicated via APPT_24H:{id}).
     */
    @Scheduled(fixedRate = 900_000)
    @Transactional
    public int send24HourAppointmentReminders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowStart = now.plusHours(23);
        LocalDateTime windowEnd = now.plusHours(25);

        List<Appointment> upcoming = appointmentRepository.findByAppointmentTimeBetweenAndStatusIn(
                windowStart, windowEnd, REMINDABLE_STATUSES
        );
        int sentCount = 0;
        for (Appointment appt : upcoming) {
            if (appt.getPatient() == null) continue;
            String timeStr = appt.getAppointmentTime().format(DATE_TIME_FMT);
            String doctorName = appt.getDoctor() != null ? appt.getDoctor().getFullName() : "Bác sĩ";
            String specialty = appt.getSpecialty() != null ? appt.getSpecialty().getName() : "Khám đa khoa";
            String room = appt.getSpecialty() != null ? appt.getSpecialty().getRoomNumber() : "";

            String subject = "[MedCare+] Nhắc lịch khám ngày mai (" + timeStr + ")";
            String body = "Xin chào " + appt.getPatient().getFullName() + ",\n\n"
                    + "Phòng khám Đa khoa MedCare+ xin nhắc bạn có lịch khám vào ngày mai:\n"
                    + "- Thời gian: " + timeStr + "\n"
                    + "- Chuyên khoa: " + specialty + (room != null && !room.isBlank() ? " (" + room + ")" : "") + "\n"
                    + "- Bác sĩ phụ trách: " + doctorName + "\n"
                    + (appt.getBookingCode() != null ? "- Mã đặt lịch: " + appt.getBookingCode() + "\n" : "")
                    + "\nVui lòng đến trước giờ hẹn 15 phút để làm thủ tục thuận tiện.\n\n"
                    + "Trân trọng,\nPhòng khám Đa khoa MedCare+";

            boolean dispatched = notificationService.dispatchDedupedEmail(
                    "APPT_24H:" + appt.getId(),
                    appt.getPatient(),
                    appt.getGuestEmail(),
                    EmailNotificationType.APPOINTMENT_REMINDER_24H,
                    subject,
                    body
            );
            if (dispatched) {
                notificationService.notifyUser(
                        appt.getPatient(),
                        NotificationType.APPOINTMENT_CONFIRMED,
                        "Nhắc lịch khám trước 24 giờ",
                        "Bạn có lịch khám chuyên khoa " + specialty + " với " + doctorName + " lúc " + timeStr + ".",
                        "/patient/portal"
                );
                sentCount++;
            }
        }
        if (sentCount > 0) {
            log.info("Dispatched {} 24-hour appointment reminder(s).", sentCount);
        }
        return sentCount;
    }

    /**
     * Runs every 30 minutes: sends exactly 1 follow-up reminder email 24 hours before medical_record.follow_up_date.
     */
    @Scheduled(fixedRate = 1_800_000)
    @Transactional
    public int send24HourFollowUpReminders() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        List<MedicalRecord> records = medicalRecordRepository.findByFollowUpDate(tomorrow);
        int sentCount = 0;
        for (MedicalRecord rec : records) {
            if (rec.getPatient() == null) continue;
            String dateStr = tomorrow.format(DATE_FMT);
            String doctorName = rec.getDoctor() != null ? rec.getDoctor().getFullName() : "Bác sĩ điều trị";
            String subject = "[MedCare+] Nhắc lịch tái khám ngày mai (" + dateStr + ")";
            String body = "Xin chào " + rec.getPatient().getFullName() + ",\n\n"
                    + "Theo hồ sơ khám trước đây với " + doctorName + ", bạn có lịch hẹn TÁI KHÁM vào ngày mai (" + dateStr + ").\n"
                    + "- Chẩn đoán lần khám trước: " + (rec.getDiagnosis() != null ? rec.getDiagnosis() : "—") + "\n"
                    + (rec.getDoctorAdvice() != null ? "- Lời dặn của bác sĩ: " + rec.getDoctorAdvice() + "\n" : "")
                    + "\nVui lòng mang theo đơn thuốc và kết quả xét nghiệm cũ khi đến tái khám.\n\n"
                    + "Trân trọng,\nPhòng khám Đa khoa MedCare+";

            boolean dispatched = notificationService.dispatchDedupedEmail(
                    "FOLLOWUP_24H:" + rec.getId(),
                    rec.getPatient(),
                    rec.getPatient().getEmail(),
                    EmailNotificationType.FOLLOW_UP_REMINDER_24H,
                    subject,
                    body
            );
            if (dispatched) {
                notificationService.notifyUser(
                        rec.getPatient(),
                        NotificationType.MEDICAL_RECORD_READY,
                        "Nhắc hẹn tái khám ngày mai (" + dateStr + ")",
                        "Bác sĩ " + doctorName + " đã hẹn bạn tái khám vào ngày " + dateStr + ". Vui lòng sắp xếp đến khám đúng hẹn.",
                        "/patient/portal"
                );
                sentCount++;
            }
        }
        return sentCount;
    }

    /**
     * Runs every 5 minutes: scans active chronic/course medication reminders and dispatches
     * deduplicated email + SSE notifications for due HH:mm slots.
     */
    @Scheduled(fixedRate = 300_000)
    @Transactional
    public int sendDueMedicationReminders() {
        return sendDueMedicationRemindersAt(LocalDate.now(), LocalTime.now());
    }

    @Transactional
    public int sendDueMedicationRemindersAt(LocalDate today, LocalTime nowTime) {
        List<MedicationReminder> activeReminders = medicationReminderRepository.findActiveRemindersForDate(today);
        int sentCount = 0;
        for (MedicationReminder reminder : activeReminders) {
            if (reminder.getReminderTimes() == null || reminder.getReminderTimes().isBlank()) continue;
            for (String slotStr : reminder.getReminderTimes().split(",")) {
                String trimmed = slotStr.trim();
                if (trimmed.isEmpty()) continue;
                LocalTime slotTime;
                try {
                    slotTime = LocalTime.parse(trimmed);
                } catch (Exception ignored) {
                    continue;
                }
                // Trigger if current time is within [slotTime, slotTime + 14 minutes]
                if (!nowTime.isBefore(slotTime) && !nowTime.isAfter(slotTime.plusMinutes(14))) {
                    String dedupKey = "MED_REMINDER:" + reminder.getId() + ":" + today + ":" + trimmed;
                    if (medicationReminderService.dispatchMedicationReminder(reminder, trimmed, dedupKey)) {
                        sentCount++;
                    }
                }
            }
        }
        if (sentCount > 0) {
            log.info("Dispatched {} due medication reminder(s).", sentCount);
        }
        return sentCount;
    }

    @Transactional
    public Map<String, Integer> runAllJobsNow() {
        int appt = send24HourAppointmentReminders();
        int followUp = send24HourFollowUpReminders();
        int med = sendDueMedicationReminders();
        return Map.of(
                "appointmentReminders24h", appt,
                "followUpReminders24h", followUp,
                "medicationReminders", med
        );
    }
}
