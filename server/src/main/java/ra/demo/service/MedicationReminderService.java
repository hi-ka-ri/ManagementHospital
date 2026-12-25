package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.MedicationReminderRequest;
import ra.demo.model.dto.response.MedicationReminderResponse;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.MedicationReminder;
import ra.demo.model.entity.PrescribedMedicine;
import ra.demo.model.entity.User;
import ra.demo.model.enums.EmailNotificationType;
import ra.demo.model.enums.NotificationType;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.MedicationReminderRepository;
import ra.demo.repository.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MedicationReminderService {

    private static final Pattern HH_MM_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private final MedicationReminderRepository reminderRepository;
    private final UserRepository userRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<MedicationReminderResponse> getMyReminders(String username) {
        User patient = requireUserByUsername(username);
        return reminderRepository.findByPatientIdOrderByActiveDescCreatedAtDesc(patient.getId())
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MedicationReminderResponse> getRemindersByPatientId(Long patientId) {
        return reminderRepository.findByPatientIdOrderByActiveDescCreatedAtDesc(patientId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public MedicationReminderResponse createForPatientUsername(String username, MedicationReminderRequest req) {
        User patient = requireUserByUsername(username);
        return createForPatient(patient, req, username);
    }

    @Transactional
    public MedicationReminderResponse createForPatientId(Long patientId, MedicationReminderRequest req, String actor) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));
        return createForPatient(patient, req, actor);
    }

    private MedicationReminderResponse createForPatient(User patient, MedicationReminderRequest req, String actor) {
        String normalizedTimes = validateAndNormalizeTimes(req.getReminderTimes());
        if (req.getEndDate() != null && req.getEndDate().isBefore(req.getStartDate())) {
            throw new ApiException("Ngày kết thúc nhắc thuốc phải lớn hơn hoặc bằng ngày bắt đầu");
        }

        MedicalRecord record = null;
        if (req.getMedicalRecordId() != null) {
            record = medicalRecordRepository.findById(req.getMedicalRecordId()).orElse(null);
        }

        MedicationReminder saved = reminderRepository.save(MedicationReminder.builder()
                .patient(patient)
                .medicalRecord(record)
                .medicineName(req.getMedicineName().trim())
                .dosageInstruction(req.getDosageInstruction().trim())
                .reminderTimes(normalizedTimes)
                .chronic(req.isChronic())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .active(req.isActive())
                .createdBy(actor)
                .createdAt(LocalDateTime.now())
                .build());

        return toResponse(saved);
    }

    @Transactional
    public MedicationReminderResponse updateReminder(Long id, MedicationReminderRequest req, String requesterUsername, boolean isStaff) {
        MedicationReminder existing = reminderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch nhắc uống thuốc"));
        if (!isStaff && !existing.getPatient().getUsername().equals(requesterUsername)) {
            throw new ForbiddenException("Bạn chỉ có thể chỉnh sửa lịch nhắc uống thuốc của chính mình");
        }

        String normalizedTimes = validateAndNormalizeTimes(req.getReminderTimes());
        if (req.getEndDate() != null && req.getEndDate().isBefore(req.getStartDate())) {
            throw new ApiException("Ngày kết thúc nhắc thuốc phải lớn hơn hoặc bằng ngày bắt đầu");
        }

        existing.setMedicineName(req.getMedicineName().trim());
        existing.setDosageInstruction(req.getDosageInstruction().trim());
        existing.setReminderTimes(normalizedTimes);
        existing.setChronic(req.isChronic());
        existing.setStartDate(req.getStartDate());
        existing.setEndDate(req.getEndDate());
        existing.setActive(req.isActive());

        return toResponse(reminderRepository.save(existing));
    }

    @Transactional
    public MedicationReminderResponse toggleActive(Long id, boolean active, String requesterUsername, boolean isStaff) {
        MedicationReminder existing = reminderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch nhắc uống thuốc"));
        if (!isStaff && !existing.getPatient().getUsername().equals(requesterUsername)) {
            throw new ForbiddenException("Bạn chỉ có thể bật/tắt lịch nhắc uống thuốc của chính mình");
        }
        existing.setActive(active);
        return toResponse(reminderRepository.save(existing));
    }

    @Transactional
    public void deleteReminder(Long id, String requesterUsername, boolean isStaff) {
        MedicationReminder existing = reminderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch nhắc uống thuốc"));
        if (!isStaff && !existing.getPatient().getUsername().equals(requesterUsername)) {
            throw new ForbiddenException("Bạn chỉ có thể xóa lịch nhắc uống thuốc của chính mình");
        }
        reminderRepository.delete(existing);
    }

    /**
     * Automatically creates daily medication email reminders from a doctor's prescription
     * (especially useful for chronic disease patients who must take daily medication).
     */
    @Transactional
    public void createRemindersFromPrescription(MedicalRecord record, String reminderTimes, boolean chronic, String actor) {
        if (record == null || record.getPatient() == null
                || record.getPrescribedMedicines() == null || record.getPrescribedMedicines().isEmpty()) {
            return;
        }
        String normalizedTimes = validateAndNormalizeTimes(
                (reminderTimes != null && !reminderTimes.isBlank()) ? reminderTimes : "07:30,19:30"
        );
        LocalDate today = LocalDate.now();
        for (PrescribedMedicine pm : record.getPrescribedMedicines()) {
            reminderRepository.save(MedicationReminder.builder()
                    .patient(record.getPatient())
                    .medicalRecord(record)
                    .medicineName(pm.getMedicine().getName())
                    .dosageInstruction(pm.getInstruction() != null && !pm.getInstruction().isBlank()
                            ? pm.getInstruction()
                            : ("Uống " + pm.getQuantity() + " " + pm.getMedicine().getUnit() + " theo đơn bác sĩ"))
                    .reminderTimes(normalizedTimes)
                    .chronic(chronic)
                    .startDate(today)
                    .endDate(chronic ? null : today.plusDays(7))
                    .active(true)
                    .createdBy(actor)
                    .createdAt(LocalDateTime.now())
                    .build());
        }
    }

    /**
     * Sends an immediate test email & live SSE notification for a reminder so the user can verify end-to-end delivery.
     */
    @Transactional
    public void sendTestReminderNow(Long id, String requesterUsername, boolean isStaff) {
        MedicationReminder reminder = reminderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch nhắc uống thuốc"));
        if (!isStaff && !reminder.getPatient().getUsername().equals(requesterUsername)) {
            throw new ForbiddenException("Bạn chỉ có thể gửi thử lịch nhắc của chính mình");
        }
        String slotLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        String dedupKey = "MED_TEST:" + reminder.getId() + ":" + System.currentTimeMillis();
        dispatchMedicationReminder(reminder, slotLabel, dedupKey);
    }

    public boolean dispatchMedicationReminder(MedicationReminder reminder, String slotLabel, String dedupKey) {
        User patient = reminder.getPatient();
        String chronicTag = reminder.isChronic() ? " [Bệnh mãn tính — Uống đều hàng ngày]" : "";
        String subject = "[MedCare+] Nhắc giờ uống thuốc (" + slotLabel + "): " + reminder.getMedicineName();
        String body = "Xin chào " + patient.getFullName() + ",\n\n"
                + "Đây là email nhắc uống thuốc tự động từ Phòng khám Đa khoa MedCare+" + chronicTag + ".\n\n"
                + "THÔNG TIN UỐNG THUỐC:\n"
                + "- Khung giờ nhắc: " + slotLabel + "\n"
                + "- Tên thuốc: " + reminder.getMedicineName() + "\n"
                + "- Liều dùng & hướng dẫn bác sĩ: " + reminder.getDosageInstruction() + "\n\n"
                + "Lưu ý: Vui lòng uống thuốc đúng giờ và đúng liều theo chỉ định bác sĩ. "
                + "Tuyệt đối không tự ý ngưng thuốc (đặc biệt với thuốc điều trị bệnh mãn tính) hoặc tự thay đổi liều lượng.\n\n"
                + "Trân trọng,\nPhòng khám Đa khoa MedCare+";

        boolean dispatched = notificationService.dispatchDedupedEmail(
                dedupKey,
                patient,
                patient.getEmail(),
                EmailNotificationType.MEDICATION_REMINDER,
                subject,
                body
        );
        if (dispatched) {
            notificationService.notifyUser(
                    patient,
                    NotificationType.MEDICATION_REMINDER,
                    "Đến giờ uống thuốc (" + slotLabel + "): " + reminder.getMedicineName(),
                    reminder.getDosageInstruction(),
                    "/patient/reminders"
            );
        }
        return dispatched;
    }

    public String validateAndNormalizeTimes(String rawTimes) {
        if (rawTimes == null || rawTimes.isBlank()) {
            throw new ApiException("Vui lòng nhập ít nhất một khung giờ nhắc uống thuốc (VD: 07:30,19:30)");
        }
        Set<String> sorted = new TreeSet<>();
        for (String part : rawTimes.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            if (!HH_MM_PATTERN.matcher(trimmed).matches()) {
                throw new ApiException("Khung giờ '" + trimmed + "' không hợp lệ. Vui lòng dùng định dạng HH:mm (ví dụ: 07:30, 12:00, 19:30)");
            }
            sorted.add(trimmed);
        }
        if (sorted.isEmpty()) {
            throw new ApiException("Vui lòng nhập ít nhất một khung giờ nhắc uống thuốc");
        }
        return String.join(",", sorted);
    }

    private User requireUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    private MedicationReminderResponse toResponse(MedicationReminder r) {
        return MedicationReminderResponse.builder()
                .id(r.getId())
                .patientId(r.getPatient().getId())
                .patientName(r.getPatient().getFullName())
                .medicalRecordId(r.getMedicalRecord() != null ? r.getMedicalRecord().getId() : null)
                .medicineName(r.getMedicineName())
                .dosageInstruction(r.getDosageInstruction())
                .reminderTimes(r.getReminderTimes())
                .chronic(r.isChronic())
                .startDate(r.getStartDate())
                .endDate(r.getEndDate())
                .active(r.isActive())
                .createdBy(r.getCreatedBy())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
