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
            "Bạn là Trợ lý AI Phân luồng Chọn Khoa của Phòng khám Đa khoa MedCare+.\n"
                    + "Nguyên tắc bắt buộc:\n"
                    + "1. CHỈ giải thích ngắn gọn lý do định hướng chuyên khoa & số phòng khám dựa trên tài liệu phân luồng và danh mục chuyên khoa thực tế được cung cấp.\n"
                    + "2. TUYỆT ĐỐI KHÔNG chẩn đoán xác định bệnh, KHÔNG kê đơn thuốc, KHÔNG gợi ý thuốc hay liều lượng.\n"
                    + "3. Nếu mô tả có dấu hiệu cấp cứu nguy hiểm, khuyến cáo gọi 115 ngay lập tức.\n"
                    + "4. Luôn nhắc rõ thông tin chỉ mang tính tham khảo, cần bác sĩ thăm khám trực tiếp.\n"
                    + "5. Trả lời ngắn gọn, dễ hiểu bằng tiếng Việt (3–5 câu, không bịa thông tin ngoài danh mục khoa được cung cấp).";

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
            return "Cảm ơn bạn đã chia sẻ triệu chứng. Hiện danh mục chuyên khoa đang được cập nhật, vui lòng liên hệ Hotline 1900 6868 để được lễ tân hướng dẫn trực tiếp.";
        }

        if (llmClient.isConfigured()) {
            try {
                StringBuilder ragPrompt = new StringBuilder();
                ragPrompt.append("Danh mục chuyên khoa & cẩm nang phân luồng hiện có tại Phòng khám MedCare+:\n");
                for (Specialty s : allSpecialties) {
                    ragPrompt.append(String.format("- %s (Mã: %s, %s, Phí khám: %,.0f đ): Triệu chứng thường gặp: %s. Hướng dẫn phân luồng: %s\n",
                            s.getName(), s.getCode(), s.getRoomNumber(), s.getConsultationFee(),
                            s.getCommonSymptoms() != null ? s.getCommonSymptoms() : "",
                            s.getTriageGuidance() != null ? s.getTriageGuidance() : ""));
                }
                ragPrompt.append("\nChuyên khoa hệ thống phân luồng phù hợp nhất: ")
                        .append(matched.getName()).append(" — ").append(matched.getRoomNumber()).append(".\n");
                ragPrompt.append("Mô tả triệu chứng của khách (chỉ dùng để định hướng khoa, KHÔNG chẩn đoán, KHÔNG kê thuốc): ")
                        .append(symptoms);

                String llmText = llmClient.generateReply(TRIAGE_SYSTEM_INSTRUCTION, ragPrompt.toString());
                if (llmText != null && !llmText.isBlank()) {
                    return llmText.trim();
                }
            } catch (Exception ex) {
                log.warn("Public AI triage LLM call failed ({}), using curated RAG fallback.", ex.getMessage());
            }
        }

        StringBuilder fallback = new StringBuilder();
        fallback.append("Dựa trên mô tả triệu chứng của bạn và cẩm nang phân luồng của Phòng khám Đa khoa MedCare+, ")
                .append("bạn nên đăng ký thăm khám tại **").append(matched.getName()).append("** ")
                .append("(**").append(matched.getRoomNumber()).append("**, phí khám dự kiến **")
                .append(String.format("%,.0f VNĐ", matched.getConsultationFee())).append("**).\n\n");
        if (matched.getTriageGuidance() != null && !matched.getTriageGuidance().isBlank()) {
            fallback.append("**Thông tin tham khảo về chuyên khoa:** ").append(matched.getTriageGuidance()).append("\n\n");
        }
        fallback.append("Bác sĩ chuyên khoa sẽ thăm khám trực tiếp, đánh giá sinh hiệu và đưa ra kết luận chính xác nhất cho bạn. ")
                .append("Bạn có thể bấm nút **\"Đăng ký khám khoa này ngay\"** bên dưới để chọn bác sĩ và khung giờ trống 30 phút.");
        return fallback.toString();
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
