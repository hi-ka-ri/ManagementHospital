package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.model.dto.response.PublicAiTriageResponse;
import ra.demo.model.dto.response.SpecialtyResponse;
import ra.demo.model.entity.Specialty;
import ra.demo.repository.SpecialtyRepository;
import ra.demo.service.ai.AiRateLimiter;
import ra.demo.service.ai.LlmClient;

import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class PublicAiTriageService {

    public static final String TRIAGE_DISCLAIMER =
            "Lưu ý miễn trừ trách nhiệm y tế: Kết quả phân luồng của AI chỉ mang tính tham khảo định hướng chuyên khoa, "
                    + "KHÔNG phải chẩn đoán bệnh và KHÔNG thay thế thăm khám trực tiếp của bác sĩ. "
                    + "Nếu có dấu hiệu nguy hiểm (đau ngực, khó thở, ngất xỉu, chảy máu nhiều, co giật...), "
                    + "hãy gọi cấp cứu 115 hoặc đến cơ sở y tế gần nhất ngay lập tức.";

    private static final String TRIAGE_SYSTEM_INSTRUCTION =
            "Bạn là bộ phận Lễ tân AI chỉ làm nhiệm vụ điều hướng chọn chuyên khoa tại Phòng khám Đa khoa MedCare+.\n"
                    + "QUY TẮC TUYỆT ĐỐI:\n"
                    + "1. CHỈ trả lời đúng 1–2 câu ngắn gọn để hướng dẫn khách đăng ký đúng TÊN CHUYÊN KHOA và SỐ PHÒNG KHÁM được cung cấp.\n"
                    + "2. TUYỆT ĐỐI KHÔNG phân tích, đánh giá tình trạng bệnh, KHÔNG suy đoán nguyên nhân hay liệt kê các bệnh có thể mắc (không nói 'có thể bạn bị...', 'dấu hiệu của bệnh...').\n"
                    + "3. TUYỆT ĐỐI KHÔNG chẩn đoán, KHÔNG kê đơn, KHÔNG tư vấn thuốc hay mẹo tự điều trị tại nhà.\n"
                    + "4. Không bịa thêm thông tin ngoài tên chuyên khoa, số phòng khám và phí khám được cung cấp.\n"
                    + "5. Mẫu câu chuẩn: \"Dựa trên thông tin bạn chia sẻ, bạn nên đăng ký khám tại **[Tên chuyên khoa]** (**[Số phòng]**). Vui lòng đặt lịch để bác sĩ chuyên khoa trực tiếp thăm khám cho bạn.\"";

    private static final int MAX_TRIAGE_REPLY_LENGTH = 360;
    private static final List<String> FORBIDDEN_EVALUATION_PHRASES = List.of(
            "có thể bạn bị", "có thể là bệnh", "nguy cơ mắc", "khả năng cao bạn bị",
            "dấu hiệu của bệnh", "nguyên nhân gây ra", "chẩn đoán sơ bộ",
            "nên uống thuốc", "dùng thuốc", "bạn đang bị bệnh"
    );

    private static final List<Pattern> EMERGENCY_PATTERNS = List.of(
            "đau ngực dữ dội", "đau thắt ngực", "khó thở dữ dội", "khó thở", "ngạt thở",
            "ngất xỉu", "bất tỉnh", "chảy máu nhiều", "nôn ra máu", "ho ra máu",
            "co giật", "đột quỵ", "liệt nửa người", "méo miệng", "cấp cứu"
    ).stream().map(p -> Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(p) + "(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)).toList();

    /** Curated clinic RAG triage handbook keyed by specialty code */
    private static final Map<String, List<String>> TRIAGE_KNOWLEDGE_KEYWORDS = Map.of(
            "TIEU_HOA", List.of("thượng vị", "dạ dày", "ợ chua", "ợ nóng", "trào ngược", "đau bụng", "tiêu chảy", "táo bón", "buồn nôn", "đầy hơi", "khó tiêu", "đại tràng", "gan", "mật"),
            "TAI_MUI_HONG", List.of("tai", "ù tai", "đau tai", "mũi", "nghẹt mũi", "chảy mũi", "xoang", "viêm xoang", "họng", "đau họng", "rát họng", "khàn tiếng", "amidan", "ho kéo dài", "hắt hơi"),
            "TIM_MACH", List.of("huyết áp", "tim đập nhanh", "hồi hộp", "đánh trống ngực", "mạch", "tim mạch", "tức ngực nhẹ", "chóng mặt đứng lên", "mỡ máu"),
            "DA_LIEU", List.of("da", "ngứa", "mẩn đỏ", "nổi mề đay", "dị ứng da", "mụn", "viêm da", "vảy nến", "nấm da", "phát ban", "rụng tóc"),
            "NHI_KHOA", List.of("bé", "trẻ em", "trẻ nhỏ", "con tôi", "cháu", "sơ sinh", "biếng ăn", "sốt ở trẻ", "tiêm chủng", "nhi"),
            "NOI_TONG_QUAT", List.of("sốt", "mệt mỏi", "đau đầu", "cảm cúm", "khám tổng quát", "sức khỏe định kỳ", "đau nhức", "tiểu đường", "mất ngủ", "cơ xương khớp", "đau lưng")
    );

    private final SpecialtyRepository specialtyRepository;
    private final LlmClient llmClient;
    private final AiRateLimiter aiRateLimiter;

    @Transactional(readOnly = true)
    public PublicAiTriageResponse triage(String symptoms, String clientKey) {
        aiRateLimiter.checkAndConsumeGuest(clientKey);

        String cleanedSymptoms = symptoms == null ? "" : symptoms.trim().replaceAll("\\s+", " ");
        String lower = cleanedSymptoms.toLowerCase(Locale.ROOT);

        if (isEmergency(lower)) {
            return PublicAiTriageResponse.builder()
                    .emergency(true)
                    .recommendedSpecialty(null)
                    .suggestedSymptoms(cleanedSymptoms)
                    .disclaimer(TRIAGE_DISCLAIMER)
                    .reply("🚨 **Cảnh báo dấu hiệu cần cấp cứu khẩn cấp!**\n\n"
                            + "Mô tả triệu chứng của bạn có dấu hiệu nguy hiểm cần được đánh giá y tế ngay lập tức. "
                            + "Vui lòng **gọi cấp cứu 115** hoặc đến **Khoa Cấp cứu của cơ sở y tế gần nhất** ngay lúc này, "
                            + "không chờ đặt lịch khám thông thường.")
                    .build();
        }

        List<Specialty> activeSpecialties = specialtyRepository.findByActiveTrueOrderByNameAsc();
        Specialty matched = matchBestSpecialty(lower, activeSpecialties);
        SpecialtyResponse recommendedDto = matched != null ? toSpecialtyResponse(matched) : null;

        String reply = buildGroundedReply(cleanedSymptoms, matched, activeSpecialties);

        return PublicAiTriageResponse.builder()
                .emergency(false)
                .recommendedSpecialty(recommendedDto)
                .suggestedSymptoms(cleanedSymptoms)
                .disclaimer(TRIAGE_DISCLAIMER)
                .reply(reply)
                .build();
    }

    private boolean isEmergency(String lower) {
        for (Pattern p : EMERGENCY_PATTERNS) {
            if (p.matcher(lower).find()) {
                return true;
            }
        }
        return false;
    }

    private Specialty matchBestSpecialty(String lowerSymptoms, List<Specialty> specialties) {
        if (specialties.isEmpty()) {
            return null;
        }
        Specialty best = null;
        int bestScore = 0;

        for (Specialty s : specialties) {
            int score = 0;
            List<String> kbKeywords = TRIAGE_KNOWLEDGE_KEYWORDS.getOrDefault(
                    s.getCode() != null ? s.getCode().toUpperCase(Locale.ROOT) : "", List.of()
            );
            for (String kw : kbKeywords) {
                if (lowerSymptoms.contains(kw)) {
                    score += 3;
                }
            }
            if (s.getCommonSymptoms() != null) {
                for (String token : s.getCommonSymptoms().toLowerCase(Locale.ROOT).split("[,;\\n]")) {
                    String t = token.trim();
                    if (t.length() >= 3 && lowerSymptoms.contains(t)) {
                        score += 2;
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }

        if (best != null) {
            return best;
        }
        // Fallback to General Internal Medicine if no specific specialty matched
        return specialties.stream()
                .filter(s -> "NOI_TONG_QUAT".equalsIgnoreCase(s.getCode()))
                .findFirst()
                .orElse(specialties.get(0));
    }

    private String buildGroundedReply(String symptoms, Specialty matched, List<Specialty> allSpecialties) {
        if (matched == null) {
            return "Hiện danh mục chuyên khoa đang được cập nhật. Vui lòng liên hệ Hotline 1900 6868 để lễ tân hướng dẫn chọn phòng khám phù hợp.";
        }

        String strictRoutingFallback = String.format(
                "Dựa trên thông tin bạn chia sẻ, bạn nên đăng ký khám tại **%s** (**%s**, phí khám dự kiến **%,.0f VNĐ**). "
                        + "Vui lòng bấm **\"Đăng ký khám khoa này ngay\"** bên dưới để bác sĩ chuyên khoa trực tiếp thăm khám cho bạn.",
                matched.getName(),
                matched.getRoomNumber(),
                matched.getConsultationFee()
        );

        if (llmClient.isConfigured()) {
            try {
                StringBuilder ragPrompt = new StringBuilder();
                ragPrompt.append("Danh mục chuyên khoa hiện có tại Phòng khám MedCare+ (CHỈ dùng để điều hướng chọn khoa):\n");
                for (Specialty s : allSpecialties) {
                    ragPrompt.append(String.format("- %s (%s, phí khám: %,.0f VNĐ)\n",
                            s.getName(), s.getRoomNumber(), s.getConsultationFee()));
                }
                ragPrompt.append("\nChuyên khoa hệ thống điều hướng phù hợp nhất: ")
                        .append(matched.getName()).append(" — ").append(matched.getRoomNumber())
                        .append(String.format(" (%,.0f VNĐ)", matched.getConsultationFee())).append(".\n");
                ragPrompt.append("Mô tả ngắn của khách (KHÔNG phân tích hay đánh giá bệnh, chỉ trả lời 1–2 câu điều hướng đến đúng khoa và phòng trên): ")
                        .append(symptoms);

                String llmText = llmClient.generateReply(TRIAGE_SYSTEM_INSTRUCTION, ragPrompt.toString());
                if (isConciseSafeRoutingReply(llmText, matched.getName())) {
                    return llmText.trim();
                }
                log.info("Filtered verbose/evaluative LLM triage reply; returning strict specialty-routing message.");
            } catch (Exception ex) {
                log.warn("Public AI triage LLM call failed ({}), using strict routing fallback.", ex.getMessage());
            }
        }

        return strictRoutingFallback;
    }

    private boolean isConciseSafeRoutingReply(String text, String expectedSpecialtyName) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_TRIAGE_REPLY_LENGTH) {
            return false;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        for (String forbidden : FORBIDDEN_EVALUATION_PHRASES) {
            if (lower.contains(forbidden)) {
                return false;
            }
        }
        return expectedSpecialtyName == null || lower.contains(expectedSpecialtyName.toLowerCase(Locale.ROOT));
    }

    private SpecialtyResponse toSpecialtyResponse(Specialty s) {
        return SpecialtyResponse.builder()
                .id(s.getId())
                .code(s.getCode())
                .name(s.getName())
                .roomNumber(s.getRoomNumber())
                .description(s.getDescription())
                .commonSymptoms(s.getCommonSymptoms())
                .consultationFee(s.getConsultationFee())
                .build();
    }
}
