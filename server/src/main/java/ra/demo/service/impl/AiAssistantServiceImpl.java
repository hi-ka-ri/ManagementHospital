package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.Medicine;
import ra.demo.model.entity.PrescribedMedicine;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.MedicineRepository;
import ra.demo.repository.ReviewRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.AiAssistantService;
import ra.demo.service.ai.AiRateLimiter;
import ra.demo.service.ai.LlmClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiAssistantServiceImpl implements AiAssistantService {

    private static final int LOW_STOCK_THRESHOLD = 20;
    private static final int MAX_CONTEXT_ITEMS = 10;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String DISCLAIMER_FOOTER =
            "\n\n---\n⚠️ *Lưu ý: Thông tin trên chỉ mang tính tham khảo, không thay thế chẩn đoán hay chỉ định trực tiếp của bác sĩ. "
                    + "Nếu bạn có triệu chứng nguy hiểm (đau ngực, khó thở, ngất xỉu, chảy máu nhiều, co giật...), "
                    + "hãy đến cơ sở y tế gần nhất hoặc gọi cấp cứu **115** ngay lập tức.*";

    private static final String SYSTEM_INSTRUCTION =
            "Bạn là trợ lý tra cứu thông tin cho hệ thống Quản lý Bệnh viện MedCare+.\n"
                    + "Nguyên tắc bắt buộc:\n"
                    + "1. CHỈ hỗ trợ tra cứu thông tin vận hành, lịch hẹn, tồn kho và hướng dẫn sử dụng hệ thống dựa trên dữ liệu tóm tắt đã ẩn danh được cung cấp.\n"
                    + "2. TUYỆT ĐỐI KHÔNG chẩn đoán bệnh, KHÔNG kê đơn thuốc, KHÔNG gợi ý thuốc mới hoặc liều lượng điều trị cụ thể.\n"
                    + "3. Nếu người dùng yêu cầu chẩn đoán hoặc gợi ý thuốc, hãy từ chối lịch sự và khuyên họ đặt lịch khám trực tiếp với bác sĩ.\n"
                    + "4. Nếu người dùng mô tả triệu chứng nguy hiểm hoặc cấp cứu (đau ngực, khó thở, ngất xỉu, chảy máu nhiều, sốt cao co giật, dấu hiệu đột quỵ...), hãy khuyên đến cơ sở y tế gần nhất hoặc gọi cấp cứu 115 ngay lập tức.\n"
                    + "5. Luôn kết thúc bằng lời nhắc rõ ràng rằng thông tin chỉ mang tính tham khảo.\n"
                    + "6. Không yêu cầu hoặc lặp lại thông tin định danh cá nhân (họ tên, số điện thoại, email, số CCCD).\n"
                    + "7. Trả lời ngắn gọn, rõ ràng bằng tiếng Việt, sử dụng markdown dễ đọc.";

    // Unicode word-boundary patterns prevent false positives from naive substring matching
    private static final List<Pattern> EMERGENCY_PATTERNS = compilePhrasePatterns(List.of(
            "đau ngực", "tức ngực", "khó thở", "ngạt thở", "ngất xỉu", "bị ngất", "bất tỉnh",
            "chảy máu nhiều", "xuất huyết nặng", "nôn ra máu", "ho ra máu", "co giật",
            "đột quỵ", "liệt nửa người", "tự tử", "tự làm hại", "cần cấp cứu"
    ));

    private static final List<Pattern> DIAGNOSIS_OR_PRESCRIPTION_PATTERNS = compilePhrasePatterns(List.of(
            "uống thuốc gì", "mua thuốc gì", "dùng thuốc gì", "nên dùng thuốc nào", "nên uống thuốc nào",
            "thuốc nào trị", "thuốc gì chữa", "kê thuốc", "kê đơn", "gợi ý đơn thuốc", "gợi ý thuốc",
            "cho tôi đơn thuốc", "chẩn đoán giúp", "chẩn đoán bệnh", "tôi bị bệnh gì", "bị bệnh gì",
            "là bệnh gì", "tư vấn chẩn đoán", "liều dùng cho", "đau đầu uống gì", "sốt uống thuốc gì",
            "phác đồ điều trị"
    ));

    private static final List<Pattern> DOCTOR_DIAGNOSIS_EXTRA_PATTERNS = compilePhrasePatterns(List.of(
            "chẩn đoán", "điều trị bệnh"
    ));

    private static final List<Pattern> PATIENT_RECORD_LOOKUP_PATTERNS = compilePhrasePatterns(List.of(
            "bệnh án", "hồ sơ", "kết quả khám", "đơn thuốc", "thuốc đã kê", "hướng dẫn uống thuốc"
    ));

    private final LlmClient llmClient;
    private final AiRateLimiter aiRateLimiter;
    private final UserRepository userRepo;
    private final AppointmentRepository appointmentRepo;
    private final MedicalRecordRepository medicalRecordRepo;
    private final MedicineRepository medicineRepo;
    private final ReviewRepository reviewRepo;

    @Override
    public String chat(String message, String username) {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        aiRateLimiter.checkAndConsume(user.getId());

        String safeMessage = normalizeWhitespace(message);
        String normalizedQuery = safeMessage.toLowerCase();

        // 1. Hard pre-LLM safety guard: emergency symptoms (word-boundary matching)
        if (matchesAny(normalizedQuery, EMERGENCY_PATTERNS)) {
            return buildEmergencyResponse();
        }

        // 2. Hard pre-LLM safety guard: refuse diagnosis & medication recommendation unconditionally
        if (isDiagnosisOrPrescriptionRequest(normalizedQuery, user.getRole())) {
            return ensureDisclaimer(buildMedicalRefusalResponse(user.getRole()));
        }

        // 3. Privacy guard: patient medical record & prescription lookups stay 100% local (zero PHI sent to LLM)
        if (user.getRole() == RoleName.PATIENT && matchesAny(normalizedQuery, PATIENT_RECORD_LOOKUP_PATTERNS)) {
            return ensureDisclaimer(handlePatientChat(normalizedQuery, user));
        }

        // 4. Call external LLM with strictly anonymized, PHI-free metadata
        if (llmClient.isConfigured()) {
            try {
                String anonymizedPrompt = buildAnonymizedPrompt(safeMessage, user);
                String llmReply = llmClient.generateReply(SYSTEM_INSTRUCTION, anonymizedPrompt);
                return ensureDisclaimer(llmReply);
            } catch (Exception ex) {
                log.warn("LLM call failed (reason={}) for userId={} (role={}), falling back to local rule-based assistant",
                        ex.getMessage(), user.getId(), user.getRole());
            }
        }

        String fallbackReply;
        if (user.getRole() == RoleName.ADMIN) {
            fallbackReply = handleAdminChat(normalizedQuery);
        } else if (user.getRole() == RoleName.DOCTOR) {
            fallbackReply = handleDoctorChat(normalizedQuery, user);
        } else {
            fallbackReply = handlePatientChat(normalizedQuery, user);
        }
        return ensureDisclaimer(fallbackReply);
    }

    @Override
    public SseEmitter streamChat(String message, String username) {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        // Enforce rate limit synchronously so HTTP 429 is returned immediately before opening SSE stream
        aiRateLimiter.checkAndConsume(user.getId());

        String safeMessage = normalizeWhitespace(message);
        String normalizedQuery = safeMessage.toLowerCase();

        // Pre-compute deterministic responses or anonymized LLM prompt on the request thread (while JPA session is open)
        String immediateReply = null;
        String anonymizedPrompt = null;
        String fallbackReply = null;

        if (matchesAny(normalizedQuery, EMERGENCY_PATTERNS)) {
            immediateReply = buildEmergencyResponse();
        } else if (isDiagnosisOrPrescriptionRequest(normalizedQuery, user.getRole())) {
            immediateReply = ensureDisclaimer(buildMedicalRefusalResponse(user.getRole()));
        } else if (user.getRole() == RoleName.PATIENT && matchesAny(normalizedQuery, PATIENT_RECORD_LOOKUP_PATTERNS)) {
            immediateReply = ensureDisclaimer(handlePatientChat(normalizedQuery, user));
        } else {
            if (llmClient.isConfigured()) {
                anonymizedPrompt = buildAnonymizedPrompt(safeMessage, user);
            }
            if (user.getRole() == RoleName.ADMIN) {
                fallbackReply = ensureDisclaimer(handleAdminChat(normalizedQuery));
            } else if (user.getRole() == RoleName.DOCTOR) {
                fallbackReply = ensureDisclaimer(handleDoctorChat(normalizedQuery, user));
            } else {
                fallbackReply = ensureDisclaimer(handlePatientChat(normalizedQuery, user));
            }
        }

        final String finalImmediate = immediateReply;
        final String finalPrompt = anonymizedPrompt;
        final String finalFallback = fallbackReply;
        final Long userId = user.getId();
        final RoleName role = user.getRole();

        SseEmitter emitter = new SseEmitter(120_000L);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> cancelled.set(true));
        emitter.onError(ex -> cancelled.set(true));

        CompletableFuture.runAsync(() -> {
            try {
                if (finalImmediate != null) {
                    emitTextInChunks(emitter, finalImmediate, cancelled);
                } else if (finalPrompt != null) {
                    StringBuilder acc = new StringBuilder();
                    try {
                        llmClient.streamReply(SYSTEM_INSTRUCTION, finalPrompt, delta -> {
                            if (cancelled.get()) return;
                            acc.append(delta);
                            sendChunk(emitter, delta, cancelled);
                        });
                        String assembled = acc.toString();
                        if (!assembled.toLowerCase().contains("tham khảo")) {
                            sendChunk(emitter, DISCLAIMER_FOOTER, cancelled);
                        }
                    } catch (Exception ex) {
                        log.warn("LLM streaming failed (reason={}) for userId={} (role={}), streaming local fallback",
                                ex.getMessage(), userId, role);
                        if (acc.isEmpty()) {
                            emitTextInChunks(emitter, finalFallback, cancelled);
                        } else if (!acc.toString().toLowerCase().contains("tham khảo")) {
                            sendChunk(emitter, DISCLAIMER_FOOTER, cancelled);
                        }
                    }
                } else {
                    emitTextInChunks(emitter, finalFallback, cancelled);
                }

                if (!cancelled.get()) {
                    emitter.send(SseEmitter.event().name("done").data(Map.of("done", true)));
                    emitter.complete();
                }
            } catch (Exception ex) {
                if (!cancelled.get()) {
                    emitter.completeWithError(ex);
                }
            }
        });

        return emitter;
    }

    private void emitTextInChunks(SseEmitter emitter, String text, AtomicBoolean cancelled) {
        if (text == null || text.isEmpty()) return;
        int chunkSize = 32;
        for (int i = 0; i < text.length() && !cancelled.get(); i += chunkSize) {
            int end = Math.min(text.length(), i + chunkSize);
            sendChunk(emitter, text.substring(i, end), cancelled);
            try {
                Thread.sleep(15);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                cancelled.set(true);
                break;
            }
        }
    }

    private void sendChunk(SseEmitter emitter, String delta, AtomicBoolean cancelled) {
        if (cancelled.get() || delta == null || delta.isEmpty()) return;
        try {
            emitter.send(SseEmitter.event().name("chunk").data(Map.of("delta", delta)));
        } catch (Exception ex) {
            cancelled.set(true);
        }
    }

    /**
     * Builds an anonymized prompt containing ZERO PII and ZERO free-text clinical PHI
     * (no fullName, username, email, phone, user IDs, free-text diagnosis, symptom notes, or patient drugs).
     */
    private String buildAnonymizedPrompt(String query, User user) {
        StringBuilder context = new StringBuilder();

        if (user.getRole() == RoleName.ADMIN) {
            long totalUsers = userRepo.count();
            long patients = userRepo.countByRole(RoleName.PATIENT);
            long doctors = userRepo.countByRole(RoleName.DOCTOR);
            long totalAppts = appointmentRepo.count();
            long totalRecords = medicalRecordRepo.count();
            long totalReviews = reviewRepo.count();

            List<Medicine> lowStock = medicineRepo.findByQuantityLessThanEqualOrderByQuantityAsc(LOW_STOCK_THRESHOLD);
            List<Medicine> meds = medicineRepo.findAll();
            String medsContext = meds.stream()
                    .limit(30)
                    .map(m -> String.format("- %s: %d %s (Đơn giá: %,.0f đ)", m.getName(), m.getQuantity(), m.getUnit(), m.getPrice()))
                    .collect(Collectors.joining("\n"));

            context.append("Vai trò người đang hỏi: Quản trị viên hệ thống.\n\n");
            context.append("Dữ liệu tổng hợp từ hệ thống (đã ẩn danh):\n");
            context.append("- Tổng số tài khoản: ").append(totalUsers)
                    .append(" (Bác sĩ: ").append(doctors).append(", Bệnh nhân: ").append(patients).append(")\n");
            context.append("- Tổng số lịch hẹn: ").append(totalAppts).append("\n");
            context.append("- Tổng số hồ sơ bệnh án: ").append(totalRecords).append("\n");
            context.append("- Tổng số đánh giá: ").append(totalReviews).append("\n");
            context.append("- Số thuốc tồn kho thấp (<= ").append(LOW_STOCK_THRESHOLD).append("): ").append(lowStock.size()).append("\n");
            context.append("- Danh mục tồn kho thuốc:\n").append(medsContext.isEmpty() ? "(Chưa có dữ liệu thuốc)" : medsContext).append("\n\n");
        } else if (user.getRole() == RoleName.DOCTOR) {
            LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
            LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);
            List<Appointment> todayAppts = appointmentRepo
                    .findByDoctorIdAndAppointmentTimeBetweenOrderByAppointmentTimeAsc(user.getId(), startOfDay, endOfDay);

            long pendingCount = appointmentRepo.countByDoctorIdAndStatus(user.getId(), AppointmentStatus.PENDING);
            long approvedCount = appointmentRepo.countByDoctorIdAndStatus(user.getId(), AppointmentStatus.APPROVED);
            long completedCount = appointmentRepo.countByDoctorIdAndStatus(user.getId(), AppointmentStatus.COMPLETED);

            StringBuilder apptsContext = new StringBuilder();
            if (todayAppts.isEmpty()) {
                apptsContext.append("Hôm nay không có lịch hẹn nào.");
            } else {
                int idx = 1;
                for (Appointment a : todayAppts) {
                    if (idx > MAX_CONTEXT_ITEMS) break;
                    apptsContext.append(String.format("- %s: Lịch khám #%d, trạng thái: %s\n",
                            a.getAppointmentTime().format(TIME_FMT), idx++, a.getStatus()));
                }
            }

            List<Medicine> meds = medicineRepo.findAll();
            String medsContext = meds.stream()
                    .limit(30)
                    .map(m -> String.format("- %s: Còn %d %s", m.getName(), m.getQuantity(), m.getUnit()))
                    .collect(Collectors.joining("\n"));

            context.append("Vai trò người đang hỏi: Bác sĩ.\n\n");
            context.append("Dữ liệu hệ thống đã ẩn danh (không chứa họ tên, triệu chứng hay ghi chú lâm sàng):\n");
            context.append("- Tổng quan lịch hẹn: Chờ duyệt=").append(pendingCount)
                    .append(", Đã duyệt=").append(approvedCount)
                    .append(", Hoàn thành=").append(completedCount).append("\n");
            context.append("- Lịch hẹn hôm nay:\n").append(apptsContext).append("\n");
            context.append("- Tồn kho thuốc hiện có:\n").append(medsContext.isEmpty() ? "(Chưa có dữ liệu thuốc)" : medsContext).append("\n\n");
        } else {
            List<Appointment> patientAppts = appointmentRepo.findByPatientIdOrderByAppointmentTimeDesc(user.getId());
            List<MedicalRecord> patientRecords = medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(user.getId());
            long activeDoctorsCount = userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR).size();

            StringBuilder apptsContext = new StringBuilder();
            if (patientAppts.isEmpty()) {
                apptsContext.append("Chưa có lịch hẹn nào.");
            } else {
                int idx = 1;
                for (Appointment a : patientAppts) {
                    if (idx > MAX_CONTEXT_ITEMS) break;
                    apptsContext.append(String.format("- Lịch #%d (%s): Trạng thái %s\n",
                            idx++, a.getAppointmentTime().format(DATE_TIME_FMT), a.getStatus()));
                }
            }

            StringBuilder recordDatesContext = new StringBuilder();
            if (patientRecords.isEmpty()) {
                recordDatesContext.append("Chưa có hồ sơ bệnh án nào.");
            } else {
                int idx = 1;
                for (MedicalRecord r : patientRecords) {
                    if (idx > MAX_CONTEXT_ITEMS) break;
                    recordDatesContext.append(String.format("- Hồ sơ #%d: tạo ngày %s (chi tiết nội dung chỉ xem trực tiếp trong mục Hồ sơ bệnh án)\n",
                            idx++,
                            r.getCreatedAt() != null ? r.getCreatedAt().format(DATE_FMT) : "N/A"));
                }
            }

            context.append("Vai trò người đang hỏi: Bệnh nhân.\n\n");
            context.append("Dữ liệu siêu dữ liệu đã ẩn danh (KHÔNG gửi họ tên, chẩn đoán tự do hay tên thuốc của bệnh nhân ra bên ngoài):\n");
            context.append("- Số lượng bác sĩ đang hoạt động trong hệ thống: ").append(activeDoctorsCount).append("\n");
            context.append("- Tổng số lịch hẹn: ").append(patientAppts.size()).append("\n");
            context.append("- Danh sách ngày giờ & trạng thái lịch hẹn:\n").append(apptsContext).append("\n");
            context.append("- Tổng số hồ sơ bệnh án: ").append(patientRecords.size()).append("\n");
            context.append("- Mốc thời gian hồ sơ bệnh án:\n").append(recordDatesContext).append("\n\n");
        }

        context.append("Câu hỏi của người dùng:\n").append(query);
        return context.toString();
    }

    private String handleAdminChat(String query) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🖥️ Trợ lý Tra cứu Vận hành (Admin)\n\n");

        if (query.contains("thống kê") || query.contains("hệ thống") || query.contains("số liệu") || query.contains("tổng quan")) {
            long totalUsers = userRepo.count();
            long patients = userRepo.countByRole(RoleName.PATIENT);
            long doctors = userRepo.countByRole(RoleName.DOCTOR);
            long totalAppts = appointmentRepo.count();
            List<Medicine> lowStock = medicineRepo.findByQuantityLessThanEqualOrderByQuantityAsc(LOW_STOCK_THRESHOLD);

            sb.append("Dưới đây là thống kê nhanh từ hệ thống:\n\n");
            sb.append("* 👥 **Tổng người dùng**: ").append(totalUsers).append(" tài khoản\n");
            sb.append("  * Bác sĩ: ").append(doctors).append("\n");
            sb.append("  * Bệnh nhân: ").append(patients).append("\n");
            sb.append("* 📅 **Tổng số lịch hẹn**: ").append(totalAppts).append(" lịch hẹn\n");
            sb.append("* 💊 **Cảnh báo kho thuốc**: ");
            if (lowStock.isEmpty()) {
                sb.append("Tất cả các thuốc trong kho đều ở mức an toàn (> ").append(LOW_STOCK_THRESHOLD).append(" đơn vị).\n");
            } else {
                sb.append("Có **").append(lowStock.size()).append("** loại thuốc sắp hết hàng:\n");
                for (Medicine m : lowStock) {
                    sb.append("  * **").append(m.getName()).append("**: Còn ").append(m.getQuantity()).append(" ").append(m.getUnit()).append("\n");
                }
            }
            sb.append("\n*Gợi ý: Bạn có thể vào mục **Quản lý kho thuốc** trên thanh Sidebar để cập nhật tồn kho.*");
        } else if (query.contains("thuốc") || query.contains("kho") || query.contains("tồn kho")) {
            List<Medicine> meds = medicineRepo.findAll();
            if (meds.isEmpty()) {
                sb.append("Hiện chưa có dữ liệu thuốc trong kho.");
            } else {
                sb.append("Danh mục tồn kho thuốc hiện tại:\n\n");
                sb.append("| Mã thuốc | Tên thuốc | Đơn giá | Số lượng tồn | Đơn vị |\n");
                sb.append("| :--- | :--- | :--- | :--- | :--- |\n");
                for (Medicine m : meds) {
                    sb.append("| #").append(m.getId())
                            .append(" | **").append(m.getName()).append("**")
                            .append(" | ").append(String.format("%,.0f đ", m.getPrice()))
                            .append(" | ").append(m.getQuantity() <= 10 ? "⚠️ " + m.getQuantity() : m.getQuantity())
                            .append(" | ").append(m.getUnit()).append(" |\n");
                }
            }
        } else if (query.contains("lịch") || query.contains("khám") || query.contains("lịch hẹn")) {
            long total = appointmentRepo.count();
            long pending = appointmentRepo.countByStatus(AppointmentStatus.PENDING);
            long approved = appointmentRepo.countByStatus(AppointmentStatus.APPROVED);
            long completed = appointmentRepo.countByStatus(AppointmentStatus.COMPLETED);
            sb.append("Tổng quan lịch hẹn toàn hệ thống:\n\n");
            sb.append("* 📅 Tổng số lịch hẹn: **").append(total).append("**\n");
            sb.append("* ⏳ Chờ duyệt (`PENDING`): **").append(pending).append("**\n");
            sb.append("* 🟢 Đã duyệt (`APPROVED`): **").append(approved).append("**\n");
            sb.append("* ✅ Hoàn thành (`COMPLETED`): **").append(completed).append("**\n");
        } else {
            sb.append("Tôi có thể hỗ trợ bạn tra cứu các thông tin vận hành sau:\n\n");
            sb.append("1. **\"Thống kê hệ thống\"**: Xem số liệu tổng quan người dùng, lịch hẹn và cảnh báo thuốc sắp hết.\n");
            sb.append("2. **\"Kiểm tra kho thuốc\"**: Xem danh mục và số lượng tồn kho thuốc.\n");
            sb.append("3. **\"Tổng số lịch hẹn\"**: Xem thống kê lịch hẹn theo trạng thái.");
        }
        return sb.toString();
    }

    private String handleDoctorChat(String query, User doctor) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🩺 Trợ lý Tra cứu Dành cho Bác sĩ\n\n");

        if (query.contains("lịch khám") || query.contains("lịch hẹn") || query.contains("hôm nay") || query.contains("lịch trực")) {
            LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
            LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);
            List<Appointment> todayAppts = appointmentRepo
                    .findByDoctorIdAndAppointmentTimeBetweenOrderByAppointmentTimeAsc(doctor.getId(), startOfDay, endOfDay);

            if (todayAppts.isEmpty()) {
                long pending = appointmentRepo.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.PENDING);
                long approved = appointmentRepo.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.APPROVED);
                long completed = appointmentRepo.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.COMPLETED);

                sb.append("Hôm nay bạn không có lịch hẹn khám nào.\n\n");
                sb.append("Tóm tắt tổng số lịch hẹn của bạn:\n");
                sb.append("* ⏳ Chờ duyệt: ").append(pending).append("\n");
                sb.append("* 🟢 Đã duyệt: ").append(approved).append("\n");
                sb.append("* ✅ Đã hoàn thành: ").append(completed).append("\n");
            } else {
                sb.append("Danh sách lịch hẹn của bạn trong ngày hôm nay:\n\n");
                sb.append("| Thời gian | Bệnh nhân | Triệu chứng ghi nhận | Trạng thái |\n");
                sb.append("| :--- | :--- | :--- | :--- |\n");
                for (Appointment a : todayAppts) {
                    sb.append("| ").append(a.getAppointmentTime().format(TIME_FMT))
                            .append(" | ").append(a.getPatient() != null ? a.getPatient().getFullName() : a.getGuestFullName())
                            .append(" | ").append(a.getSymptomDescription())
                            .append(" | `").append(a.getStatus()).append("` |\n");
                }
                sb.append("\n*Vui lòng vào mục **Lịch hẹn của tôi** để duyệt lịch hoặc lập hồ sơ bệnh án.*");
            }
        } else if (query.contains("bệnh nhân") || query.contains("khách hàng")) {
            List<User> patients = appointmentRepo.findDistinctPatientsByDoctor(doctor);
            if (patients.isEmpty()) {
                sb.append("Bạn chưa tiếp nhận bệnh nhân nào trên hệ thống.");
            } else {
                sb.append("Bạn đã tiếp nhận **").append(patients.size()).append("** bệnh nhân. Một số bệnh nhân gần đây:\n\n");
                for (int i = 0; i < Math.min(patients.size(), 5); i++) {
                    sb.append("* **").append(patients.get(i).getFullName()).append("**\n");
                }
                sb.append("\nXem đầy đủ tại mục **Bệnh nhân của tôi**.");
            }
        } else if (query.contains("thuốc") || query.contains("kho thuốc") || query.contains("tồn kho")) {
            List<Medicine> meds = medicineRepo.findAll();
            if (meds.isEmpty()) {
                sb.append("Hiện chưa có dữ liệu thuốc trong kho.");
            } else {
                sb.append("Danh mục tồn kho thuốc hiện có trong hệ thống:\n\n");
                for (Medicine m : meds) {
                    sb.append("* **").append(m.getName()).append("**: Còn ").append(m.getQuantity()).append(" ").append(m.getUnit())
                            .append(" (").append(m.getQuantity() <= 10 ? "⚠️ Sắp hết" : "Còn hàng").append(")\n");
                }
            }
        } else {
            sb.append("Tôi có thể hỗ trợ bác sĩ tra cứu nhanh các thông tin sau:\n\n");
            sb.append("1. **\"Lịch hẹn hôm nay\"**: Xem danh sách lịch khám trong ngày.\n");
            sb.append("2. **\"Danh sách bệnh nhân\"**: Xem danh sách bệnh nhân đã tiếp nhận.\n");
            sb.append("3. **\"Xem tồn kho thuốc\"**: Tra cứu số lượng thuốc hiện có trong kho.");
        }
        return sb.toString();
    }

    private String handlePatientChat(String query, User patient) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🏥 Trợ lý Tra cứu Bệnh viện MedCare+\n\n");

        if (query.contains("lịch hẹn") || query.contains("lịch khám") || query.contains("đặt lịch") || query.contains("lịch sử khám")) {
            List<Appointment> myAppts = appointmentRepo.findByPatientIdOrderByAppointmentTimeDesc(patient.getId());
            if (myAppts.isEmpty()) {
                sb.append("Bạn chưa có lịch hẹn khám nào trên hệ thống.\n\n");
                sb.append("Bạn có thể đặt lịch mới tại mục **Đặt lịch khám** trên thanh điều hướng bên trái.");
            } else {
                sb.append("Lịch sử đặt lịch khám của bạn:\n\n");
                sb.append("| Ngày khám | Bác sĩ | Triệu chứng | Trạng thái |\n");
                sb.append("| :--- | :--- | :--- | :--- |\n");
                for (Appointment a : myAppts) {
                    sb.append("| ").append(a.getAppointmentTime().format(DATE_TIME_FMT))
                            .append(" | ").append(a.getDoctor().getFullName())
                            .append(" | ").append(a.getSymptomDescription())
                            .append(" | `").append(a.getStatus()).append("` |\n");
                }
            }
        } else if (query.contains("bệnh án") || query.contains("hồ sơ") || query.contains("kết quả")) {
            List<MedicalRecord> myRecords = medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(patient.getId());
            if (myRecords.isEmpty()) {
                sb.append("Bạn chưa có hồ sơ bệnh án nào trên hệ thống.\n\n");
                sb.append("Hồ sơ bệnh án sẽ hiển thị sau khi bác sĩ hoàn tất buổi khám và cập nhật kết quả.");
            } else {
                sb.append("Tóm tắt hồ sơ bệnh án đã được bác sĩ ghi nhận (tra cứu trực tiếp nội bộ, không gửi ra dịch vụ AI bên ngoài):\n\n");
                for (MedicalRecord r : myRecords) {
                    sb.append("* **Ngày khám**: ").append(r.getCreatedAt() != null ? r.getCreatedAt().format(DATE_FMT) : "N/A").append("\n");
                    sb.append("  * **Bác sĩ phụ trách**: ").append(r.getDoctor().getFullName()).append("\n");
                    sb.append("  * **Nội dung ghi nhận**: **").append(r.getDiagnosis()).append("**\n");
                    if (r.getPrescribedMedicines() != null && !r.getPrescribedMedicines().isEmpty()) {
                        String meds = r.getPrescribedMedicines().stream()
                                .map(pm -> pm.getMedicine().getName() + " (" + pm.getQuantity() + " " + pm.getMedicine().getUnit() + ")")
                                .collect(Collectors.joining(", "));
                        sb.append("  * **Thuốc bác sĩ đã kê**: ").append(meds).append("\n");
                    }
                }
                sb.append("\nBạn có thể vào mục **Hồ sơ bệnh án** để xem chi tiết và tài liệu đính kèm.");
            }
        } else if (query.contains("thuốc") || query.contains("đơn thuốc") || query.contains("uống thuốc")) {
            List<MedicalRecord> myRecords = medicalRecordRepo.findByPatientIdOrderByCreatedAtDesc(patient.getId());
            if (myRecords.isEmpty()) {
                sb.append("Bạn chưa có đơn thuốc nào do bác sĩ kê trên hệ thống.");
            } else {
                MedicalRecord latest = myRecords.get(0);
                if (latest.getPrescribedMedicines() == null || latest.getPrescribedMedicines().isEmpty()) {
                    sb.append("Hồ sơ khám gần nhất của bạn không có thuốc kê toa.");
                } else {
                    sb.append("Thông tin đơn thuốc đã được bác sĩ kê trong hồ sơ ngày ")
                            .append(latest.getCreatedAt() != null ? latest.getCreatedAt().format(DATE_FMT) : "N/A")
                            .append(" (tra cứu trực tiếp nội bộ):\n\n");
                    for (PrescribedMedicine pm : latest.getPrescribedMedicines()) {
                        sb.append("* 💊 **").append(pm.getMedicine().getName()).append("** (Số lượng: ")
                                .append(pm.getQuantity()).append(" ").append(pm.getMedicine().getUnit()).append(")\n");
                        sb.append("  * *Chỉ dẫn từ bác sĩ*: ")
                                .append(pm.getInstruction() != null && !pm.getInstruction().isBlank()
                                        ? pm.getInstruction()
                                        : "Sử dụng đúng theo chỉ dẫn trực tiếp của bác sĩ.")
                                .append("\n");
                    }
                }
            }
        } else if (query.contains("bác sĩ") || query.contains("tìm bác sĩ") || query.contains("chuyên gia")) {
            List<User> activeDoctors = userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR);
            if (activeDoctors.isEmpty()) {
                sb.append("Hiện chưa có bác sĩ nào đang hoạt động trên hệ thống.");
            } else {
                sb.append("Danh sách bác sĩ hiện đang hoạt động tại phòng khám:\n\n");
                for (User doc : activeDoctors) {
                    sb.append("* 👨‍⚕️ **").append(doc.getFullName()).append("**\n");
                }
                sb.append("\nBạn có thể vào mục **Tìm bác sĩ** để xem đánh giá và đặt lịch khám trực tiếp.");
            }
        } else {
            sb.append("Tôi có thể hỗ trợ bạn tra cứu các thông tin sau trong hệ thống:\n\n");
            sb.append("1. **\"Xem lịch khám của tôi\"**: Kiểm tra lịch hẹn sắp tới và lịch sử đặt khám.\n");
            sb.append("2. **\"Xem bệnh án của tôi\"**: Tra cứu hồ sơ bệnh án đã được bác sĩ ghi nhận.\n");
            sb.append("3. **\"Xem đơn thuốc của tôi\"**: Xem lại hướng dẫn dùng thuốc trong hồ sơ gần nhất.\n");
            sb.append("4. **\"Danh sách bác sĩ\"**: Xem danh sách bác sĩ đang hoạt động để đặt lịch.");
        }
        return sb.toString();
    }

    private boolean isDiagnosisOrPrescriptionRequest(String normalizedQuery, RoleName role) {
        if (matchesAny(normalizedQuery, DIAGNOSIS_OR_PRESCRIPTION_PATTERNS)) {
            return true;
        }
        return role == RoleName.DOCTOR && matchesAny(normalizedQuery, DOCTOR_DIAGNOSIS_EXTRA_PATTERNS);
    }

    private String buildMedicalRefusalResponse(RoleName role) {
        if (role == RoleName.DOCTOR) {
            return "### 🩺 Trợ lý Tra cứu Dành cho Bác sĩ\n\n"
                    + "Trợ lý AI **không** hỗ trợ chẩn đoán bệnh, đề xuất phác đồ hay gợi ý đơn thuốc điều trị.\n\n"
                    + "Tôi chỉ hỗ trợ tra cứu thông tin trong hệ thống như **lịch hẹn hôm nay**, **danh sách bệnh nhân đã tiếp nhận**, và **tồn kho thuốc khả dụng**.";
        }
        return "### 🏥 Trợ lý Tra cứu Bệnh viện MedCare+\n\n"
                + "Tôi **không thể** chẩn đoán bệnh hoặc gợi ý thuốc điều trị thay cho bác sĩ.\n\n"
                + "Bạn vui lòng vào mục **Đặt lịch khám** để đặt lịch trực tiếp với bác sĩ chuyên khoa hoặc đến cơ sở y tế để được thăm khám an toàn.";
    }

    private String buildEmergencyResponse() {
        return "### 🚨 Cảnh báo tình huống khẩn cấp\n\n"
                + "Bạn vừa mô tả dấu hiệu có thể nguy hiểm đến tính mạng. Trợ lý AI **không thể** xử lý cấp cứu hoặc thay thế bác sĩ.\n\n"
                + "* Hãy **gọi cấp cứu 115** ngay lập tức hoặc đến phòng cấp cứu tại cơ sở y tế gần nhất.\n"
                + "* Không tự ý mua hoặc dùng thêm thuốc khi chưa có chỉ định của bác sĩ."
                + DISCLAIMER_FOOTER;
    }

    private String ensureDisclaimer(String text) {
        if (text == null || text.isBlank()) {
            return "Hiện chưa thể tạo phản hồi. Vui lòng thử lại sau." + DISCLAIMER_FOOTER;
        }
        String lower = text.toLowerCase();
        if (lower.contains("chỉ mang tính tham khảo") && lower.contains("115")) {
            return text;
        }
        return text + DISCLAIMER_FOOTER;
    }

    private static List<Pattern> compilePhrasePatterns(List<String> phrases) {
        return phrases.stream()
                .map(p -> Pattern.compile("(?<!\\p{L})" + Pattern.quote(p) + "(?!\\p{L})",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE))
                .toList();
    }

    private static boolean matchesAny(String text, List<Pattern> patterns) {
        for (Pattern pattern : patterns) {
            if (pattern.matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeWhitespace(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().replaceAll("\\s+", " ");
    }
}
