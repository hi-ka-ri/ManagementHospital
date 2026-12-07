package ra.demo.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ra.demo.exception.ApiException;
import ra.demo.model.entity.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.*;
import ra.demo.service.AiAssistantService;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiAssistantServiceImpl implements AiAssistantService {
    @Value("${gemini.api.key:}")
    private String apiKey;

    private final ObjectMapper objectMapper;
    private final UserRepository userRepo;
    private final AppointmentRepository appointmentRepo;
    private final MedicalRecordRepository medicalRecordRepo;
    private final MedicineRepository medicineRepo;
    private final ReviewRepository reviewRepo;

    @Override
    public String chat(String message, String username) {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ApiException("Không tìm thấy người dùng"));

        // Attempt to connect to Google Gemini API if key is present
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            try {
                String prompt = buildPromptWithContext(message, user);
                return callGeminiApi(prompt);
            } catch (Exception e) {
                System.err.println("Gemini API call failed, falling back to local chat rules. Error: " + e.getMessage());
            }
        }

        // Offline Rule-based fallback
        String query = message.toLowerCase().trim();
        if (user.getRole() == RoleName.ADMIN) {
            return handleAdminChat(query, user);
        } else if (user.getRole() == RoleName.DOCTOR) {
            return handleDoctorChat(query, user);
        } else {
            return handlePatientChat(query, user);
        }
    }

    private String buildPromptWithContext(String query, User user) {
        StringBuilder context = new StringBuilder();
        if (user.getRole() == RoleName.ADMIN) {
            long totalUsers = userRepo.count();
            long patients = userRepo.countByRole(RoleName.PATIENT);
            long doctors = userRepo.countByRole(RoleName.DOCTOR);
            long totalAppts = appointmentRepo.count();
            long totalRecords = medicalRecordRepo.count();
            long totalReviews = reviewRepo.count();

            List<Medicine> meds = medicineRepo.findAll();
            String medsContext = meds.stream()
                    .map(m -> String.format("- %s: %d %s (Giá: %,.0f đ)", m.getName(), m.getQuantity(), m.getUnit(), m.getPrice()))
                    .collect(Collectors.joining("\n"));

            context.append("Bạn là Trợ lý Vận hành AI chuyên nghiệp của phòng khám HospitalManagement.\n");
            context.append("Người đang nói chuyện là Admin hệ thống: ").append(user.getFullName()).append(".\n\n");
            context.append("Dữ liệu vận hành thực tế hiện tại từ cơ sở dữ liệu:\n");
            context.append("- Tổng số người dùng: ").append(totalUsers).append(" (Bác sĩ: ").append(doctors).append(", Bệnh nhân: ").append(patients).append(")\n");
            context.append("- Tổng số lịch hẹn: ").append(totalAppts).append("\n");
            context.append("- Tổng số hồ sơ bệnh án: ").append(totalRecords).append("\n");
            context.append("- Tổng số lượt đánh giá sao: ").append(totalReviews).append("\n");
            context.append("- Danh sách và tồn kho thuốc hiện tại:\n").append(medsContext).append("\n\n");
            context.append("Nhiệm vụ: Trả lời câu hỏi của Admin dưới đây dựa trên dữ liệu trên. ");
            context.append("Hãy trình bày ngắn gọn, sạch sẽ bằng tiếng Việt, dùng markdown (in đậm, gạch đầu dòng, bảng dữ liệu nếu thống kê).\n\n");
            context.append("Câu hỏi của Admin: \"").append(query).append("\"\n");
        } else if (user.getRole() == RoleName.DOCTOR) {
            List<Appointment> doctorAppts = appointmentRepo.findAll().stream()
                    .filter(a -> a.getDoctor().getId().equals(user.getId()))
                    .collect(Collectors.toList());

            List<Appointment> todayAppts = doctorAppts.stream()
                    .filter(a -> a.getAppointmentTime().toLocalDate().equals(LocalDate.now()))
                    .collect(Collectors.toList());

            String apptsContext = todayAppts.isEmpty() ? "Hôm nay bạn không có lịch hẹn khám nào." :
                    todayAppts.stream()
                            .map(a -> String.format("- %s: Bệnh nhân %s, triệu chứng: %s, trạng thái: %s",
                                    a.getAppointmentTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                                    a.getPatient().getFullName(),
                                    a.getSymptomDescription(),
                                    a.getStatus()))
                            .collect(Collectors.joining("\n"));

            List<Medicine> meds = medicineRepo.findAll();
            String medsContext = meds.stream()
                    .map(m -> String.format("- %s: Còn %d %s trong kho", m.getName(), m.getQuantity(), m.getUnit()))
                    .collect(Collectors.joining("\n"));

            context.append("Bạn là Trợ lý Lâm sàng AI chuyên nghiệp hỗ trợ bác sĩ tại phòng khám HospitalManagement.\n");
            context.append("Bác sĩ đang đăng nhập và trò chuyện là: ").append(user.getFullName()).append(".\n\n");
            context.append("Dữ liệu thực tế ngày hôm nay từ cơ sở dữ liệu của bác sĩ:\n");
            context.append("- Các lịch hẹn khám bệnh hôm nay của bạn:\n").append(apptsContext).append("\n");
            context.append("- Số lượng thuốc khả dụng trong kho để bác sĩ kê đơn:\n").append(medsContext).append("\n\n");
            context.append("Nhiệm vụ: Hãy tư vấn y khoa và cung cấp câu trả lời chuyên nghiệp, ngắn gọn nhất cho bác sĩ bằng tiếng Việt. ");
            context.append("Định dạng bằng markdown, in đậm thuốc hoặc tên bệnh nhân khi cần.\n\n");
            context.append("Câu hỏi của Bác sĩ: \"").append(query).append("\"\n");
        } else {
            List<Appointment> patientAppts = appointmentRepo.findAll().stream()
                    .filter(a -> a.getPatient().getId().equals(user.getId()))
                    .collect(Collectors.toList());

            List<MedicalRecord> patientRecords = medicalRecordRepo.findAll().stream()
                    .filter(r -> r.getPatient().getId().equals(user.getId()))
                    .collect(Collectors.toList());

            String apptsContext = patientAppts.isEmpty() ? "Bạn chưa đặt lịch hẹn khám nào." :
                    patientAppts.stream()
                            .map(a -> String.format("- Ngày %s: Khám với BS %s, trạng thái lịch: %s",
                                    a.getAppointmentTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                                    a.getDoctor().getFullName(),
                                    a.getStatus()))
                            .collect(Collectors.joining("\n"));

            String recordsContext = patientRecords.isEmpty() ? "Bạn chưa có hồ sơ bệnh án nào." :
                    patientRecords.stream()
                            .map(r -> {
                                String meds = r.getPrescribedMedicines() == null ? "Không kê thuốc" :
                                        r.getPrescribedMedicines().stream()
                                                .map(pm -> pm.getMedicine().getName() + " (" + pm.getQuantity() + " " + pm.getMedicine().getUnit() + " - " + pm.getInstruction() + ")")
                                                .collect(Collectors.joining(", "));
                                return String.format("- Ngày khám %s: BS %s chẩn đoán '%s'. Thuốc kê: %s",
                                        r.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                                        r.getDoctor().getFullName(),
                                        r.getDiagnosis(),
                                        meds);
                            })
                            .collect(Collectors.joining("\n"));

            context.append("Bạn là Bác sĩ Tư vấn Y khoa AI vô cùng ân cần, chu đáo và nhiệt tình của phòng khám HospitalManagement.\n");
            context.append("Bệnh nhân đang hỏi là bạn: ").append(user.getFullName()).append(".\n\n");
            context.append("Bệnh sử thực tế của bệnh nhân này từ cơ sở dữ liệu:\n");
            context.append("- Lịch sử các lần đặt khám:\n").append(apptsContext).append("\n");
            context.append("- Các bệnh án và đơn thuốc cũ đã điều trị:\n").append(recordsContext).append("\n\n");
            context.append("Nhiệm vụ: Trả lời câu hỏi triệu chứng hoặc hỗ trợ y tế của bệnh nhân một cách nhẹ nhàng, dễ hiểu nhất. ");
            context.append("Khuyên dùng thuốc phù hợp theo lịch sử hoặc gợi ý đi tái khám nếu cần. ");
            context.append("Luôn thêm lời dặn dò ân cần và lưu ý đi khám trực tiếp hoặc gọi cấp cứu nếu có triệu chứng nguy hiểm. ");
            context.append("Trả lời bằng tiếng Việt, sử dụng định dạng markdown thân thiện.\n\n");
            context.append("Câu hỏi của Bệnh nhân: \"").append(query).append("\"\n");
        }
        return context.toString();
    }

    private String callGeminiApi(String prompt) {
        try {
            var requestBodyMap = java.util.Map.of(
                    "contents", List.of(
                            java.util.Map.of(
                                    "parts", List.of(
                                            java.util.Map.of("text", prompt)
                                    )
                            )
                    )
            );

            String jsonRequest = objectMapper.writeValueAsString(requestBodyMap);
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=" + apiKey.trim();

            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(java.time.Duration.ofSeconds(10))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonRequest, java.nio.charset.StandardCharsets.UTF_8))
                    .timeout(java.time.Duration.ofSeconds(15))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new ApiException("Gemini API error " + response.statusCode() + ": " + response.body());
            }

            var responseNode = objectMapper.readTree(response.body());
            var candidates = responseNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                var content = candidates.get(0).path("content");
                var parts = content.path("parts");
                if (parts.isArray() && parts.size() > 0) {
                    return parts.get(0).path("text").asText();
                }
            }

            throw new ApiException("Mẫu phản hồi từ Gemini API không hợp lệ");
        } catch (Exception e) {
            throw new RuntimeException("Lỗi kết nối Gemini API: " + e.getMessage(), e);
        }
    }

    private String handleAdminChat(String query, User admin) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🖥️ Trợ lý Hệ thống AI (Vận hành & Thống kê)\n\n");
        sb.append("Xin chào Admin **").append(admin.getFullName()).append("**, ");

        if (query.contains("thống kê") || query.contains("hệ thống") || query.contains("số liệu") || query.contains("tổng quan")) {
            long totalUsers = userRepo.count();
            long patients = userRepo.countByRole(RoleName.PATIENT);
            long doctors = userRepo.countByRole(RoleName.DOCTOR);
            long totalAppts = appointmentRepo.count();
            
            List<Medicine> lowStock = medicineRepo.findAll().stream()
                    .filter(m -> m.getQuantity() <= 20)
                    .collect(Collectors.toList());

            sb.append("dưới đây là báo cáo thống kê nhanh từ hệ thống:\n\n");
            sb.append("* 👥 **Tổng người dùng**: ").append(totalUsers).append(" tài khoản\n");
            sb.append("  * Bác sĩ: ").append(doctors).append("\n");
            sb.append("  * Bệnh nhân: ").append(patients).append("\n");
            sb.append("* 📅 **Tổng số lịch hẹn**: ").append(totalAppts).append(" lịch hẹn\n");
            sb.append("* 💊 **Cảnh báo kho thuốc**: ");
            if (lowStock.isEmpty()) {
                sb.append("Tất cả các thuốc trong kho đều ở mức an toàn (> 20 đơn vị).\n");
            } else {
                sb.append("Có **").append(lowStock.size()).append("** loại thuốc sắp hết hàng:\n");
                for (Medicine m : lowStock) {
                    sb.append("  * **").append(m.getName()).append("**: Còn ").append(m.getQuantity()).append(" ").append(m.getUnit()).append("\n");
                }
            }
            sb.append("\n*Mẹo: Bạn có thể vào trang **Quản lý kho thuốc** trên thanh Sidebar để cập nhật thêm hàng.*");
        } else if (query.contains("thuốc") || query.contains("kho") || query.contains("tồn kho")) {
            List<Medicine> meds = medicineRepo.findAll();
            sb.append("đây là danh mục thuốc hiện tại trong kho của phòng khám:\n\n");
            sb.append("| Mã thuốc | Tên thuốc | Đơn giá | Số lượng tồn | Đơn vị |\n");
            sb.append("| :--- | :--- | :--- | :--- | :--- |\n");
            for (Medicine m : meds) {
                sb.append("| #").append(m.getId())
                  .append(" | **").append(m.getName()).append("**")
                  .append(" | ").append(String.format("%,.0f đ", m.getPrice()))
                  .append(" | ").append(m.getQuantity() <= 10 ? "⚠️ " + m.getQuantity() : m.getQuantity())
                  .append(" | ").append(m.getUnit()).append(" |\n");
            }
            sb.append("\nBạn có thể nhấn nút **Thêm thuốc mới** trên trang Quản lý kho thuốc để đăng ký thêm.");
        } else if (query.contains("lịch") || query.contains("khám") || query.contains("lịch hẹn")) {
            long total = appointmentRepo.count();
            sb.append("hệ thống hiện tại ghi nhận tổng cộng **").append(total).append("** lịch hẹn của bệnh nhân đặt qua website.\n");
            sb.append("Các trạng thái lịch bao gồm: Chờ duyệt (`PENDING`), Đã duyệt (`APPROVED`), và Đã hoàn thành (`COMPLETED`).\n");
            sb.append("Bạn có thể duyệt hoặc từ chối lịch khám ở trang **Quản lý lịch hẹn**.");
        } else {
            sb.append("tôi có thể giúp gì cho bạn hôm nay?\n\n");
            sb.append("Bạn có thể yêu cầu tôi thực hiện các câu hỏi sau:\n");
            sb.append("1. **\"Thống kê hệ thống\"**: Xem số liệu tổng quan người dùng, lịch khám và cảnh báo thuốc sắp hết.\n");
            sb.append("2. **\"Kiểm tra kho thuốc\"**: Xem danh sách toàn bộ thuốc tồn kho và giá tiền.\n");
            sb.append("3. **\"Tổng số lịch hẹn\"**: Xem thông tin về lịch sử đặt lịch khám bệnh.");
        }
        return sb.toString();
    }

    private String handleDoctorChat(String query, User doctor) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🩺 Trợ lý Lâm sàng AI (Dành cho Bác sĩ)\n\n");
        sb.append("Chào Bác sĩ **").append(doctor.getFullName()).append("**, ");

        List<Appointment> allAppts = appointmentRepo.findAll().stream()
                .filter(a -> a.getDoctor().getId().equals(doctor.getId()))
                .collect(Collectors.toList());

        if (query.contains("lịch khám") || query.contains("lịch hẹn") || query.contains("hôm nay") || query.contains("lịch trực")) {
            List<Appointment> todayAppts = allAppts.stream()
                    .filter(a -> a.getAppointmentTime().toLocalDate().equals(LocalDate.now()))
                    .collect(Collectors.toList());

            if (todayAppts.isEmpty()) {
                sb.append("hôm nay bạn không có lịch hẹn khám nào từ bệnh nhân.\n\n");
                sb.append("Tóm tắt tổng số lịch hẹn của bạn từ trước tới nay:\n");
                long completed = allAppts.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
                long approved = allAppts.stream().filter(a -> a.getStatus() == AppointmentStatus.APPROVED).count();
                long pending = allAppts.stream().filter(a -> a.getStatus() == AppointmentStatus.PENDING).count();

                sb.append("* ⏳ Chờ duyệt: ").append(pending).append("\n");
                sb.append("* 🟢 Đã duyệt: ").append(approved).append("\n");
                sb.append("* ✅ Đã xong: ").append(completed).append("\n");
            } else {
                sb.append("dưới đây là danh sách lịch khám của bạn trong ngày hôm nay:\n\n");
                sb.append("| Thời gian | Bệnh nhân | Triệu chứng ban đầu | Trạng thái |\n");
                sb.append("| :--- | :--- | :--- | :--- |\n");
                DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");
                for (Appointment a : todayAppts) {
                    sb.append("| ").append(a.getAppointmentTime().format(timeFmt))
                      .append(" | ").append(a.getPatient().getFullName())
                      .append(" | ").append(a.getSymptomDescription())
                      .append(" | `").append(a.getStatus()).append("` |\n");
                }
                sb.append("\n*Bác sĩ vui lòng truy cập trang **Lịch hẹn của tôi** để tiến hành duyệt hoặc tạo bệnh án khi khám xong.*");
            }
        } else if (query.contains("bệnh nhân") || query.contains("khách hàng")) {
            List<String> patientNames = allAppts.stream()
                    .map(a -> a.getPatient().getFullName())
                    .distinct()
                    .collect(Collectors.toList());

            if (patientNames.isEmpty()) {
                sb.append("bạn chưa tiếp nhận điều trị cho bệnh nhân nào trên hệ thống.");
            } else {
                sb.append("bạn đã từng thăm khám cho **").append(patientNames.size()).append("** bệnh nhân khác nhau. Một số bệnh nhân gần đây:\n\n");
                for (int i = 0; i < Math.min(patientNames.size(), 5); i++) {
                    sb.append("* **").append(patientNames.get(i)).append("**\n");
                }
            }
        } else if (query.contains("thuốc") || query.contains("kho thuốc") || query.contains("tồn kho")) {
            List<Medicine> meds = medicineRepo.findAll();
            sb.append("dưới đây là danh mục thuốc khả dụng trong kho để kê đơn bệnh án:\n\n");
            for (Medicine m : meds) {
                sb.append("* **").append(m.getName()).append("**: Còn ").append(m.getQuantity()).append(" ").append(m.getUnit())
                  .append(" (").append(m.getQuantity() <= 10 ? "⚠️ Kho sắp hết" : "Ổn định").append(")\n");
            }
        } else if (query.contains("chẩn đoán") || query.contains("bệnh lý") || query.contains("tư vấn")) {
            sb.append("tôi có thể gợi ý hướng điều trị cho một số bệnh lý phổ biến:\n\n");
            sb.append("1. **Viêm phế quản cấp**: Kê kháng sinh (Klacid, Augmentin), giảm ho long đờm (Acemuc), hạ sốt (Panadol).\n");
            sb.append("2. **Trào ngược dạ dày (GERD)**: Kê ức chế bơm Proton (Nexium 40mg), trung hòa acid dạ dày (Gaviscon), tăng co thắt thực quản (Motilium M).\n");
            sb.append("3. **Viêm da cơ địa**: Kê kháng histamin giảm ngứa (Telfast), thuốc bôi ngoài da kháng viêm (Fucicort), vệ sinh bằng sữa tắm nhẹ dịu (Cetaphil).\n");
        } else {
            sb.append("tôi có thể giúp gì cho bạn hôm nay?\n\n");
            sb.append("Bạn có thể đặt câu hỏi cho tôi:\n");
            sb.append("1. **\"Lịch hẹn hôm nay\"**: Xem danh sách lịch khám của bác sĩ trong ngày.\n");
            sb.append("2. **\"Danh sách bệnh nhân\"**: Xem danh sách người bệnh đã thăm khám.\n");
            sb.append("3. **\"Xem tồn kho thuốc\"**: Tra cứu số lượng thuốc khả dụng để kê đơn.\n");
            sb.append("4. **\"Tư vấn chẩn đoán\"**: Gợi ý các đơn thuốc mẫu thông dụng.");
        }
        return sb.toString();
    }

    private String handlePatientChat(String query, User patient) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🏥 Bác sĩ Tư vấn AI (Hỗ trợ Bệnh nhân)\n\n");
        sb.append("Xin chào bạn **").append(patient.getFullName()).append("**, tôi là bác sĩ tư vấn tự động của phòng khám. ");

        List<Appointment> myAppts = appointmentRepo.findAll().stream()
                .filter(a -> a.getPatient().getId().equals(patient.getId()))
                .collect(Collectors.toList());

        List<MedicalRecord> myRecords = medicalRecordRepo.findAll().stream()
                .filter(r -> r.getPatient().getId().equals(patient.getId()))
                .collect(Collectors.toList());

        if (query.contains("lịch hẹn") || query.contains("lịch khám") || query.contains("đặt lịch") || query.contains("lịch sử khám")) {
            if (myAppts.isEmpty()) {
                sb.append("bạn chưa đăng ký lịch hẹn khám nào tại phòng khám của chúng tôi.\n\n");
                sb.append("Bạn có thể đặt lịch hẹn mới dễ dàng bằng cách chọn mục **Đặt lịch khám** ở thanh điều hướng bên trái và chọn bác sĩ mong muốn.");
            } else {
                sb.append("dưới đây là lịch sử đặt lịch hẹn khám của bạn:\n\n");
                sb.append("| Ngày khám | Bác sĩ | Triệu chứng | Trạng thái |\n");
                sb.append("| :--- | :--- | :--- | :--- |\n");
                DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
                for (Appointment a : myAppts) {
                    sb.append("| ").append(a.getAppointmentTime().format(dayFmt))
                      .append(" | ").append(a.getDoctor().getFullName())
                      .append(" | ").append(a.getSymptomDescription())
                      .append(" | `").append(a.getStatus()).append("` |\n");
                }
                sb.append("\nNếu lịch ở trạng thái `PENDING` (Đang chờ), vui lòng đợi điện thoại xác nhận của phòng khám hoặc thông báo duyệt của bác sĩ nhé!");
            }
        } else if (query.contains("bệnh án") || query.contains("hồ sơ") || query.contains("chẩn đoán") || query.contains("kết quả")) {
            if (myRecords.isEmpty()) {
                sb.append("bạn chưa có hồ sơ bệnh án nào được tạo trên hệ thống.\n\n");
                sb.append("Bệnh án sẽ được bác sĩ lập sau khi bạn hoàn thành buổi khám trực tiếp tại phòng khám.");
            } else {
                sb.append("dưới đây là tóm tắt kết quả chẩn đoán bệnh án gần đây của bạn:\n\n");
                for (MedicalRecord r : myRecords) {
                    sb.append("* **Ngày khám**: ").append(r.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append("\n");
                    sb.append("  * **Bác sĩ chẩn đoán**: ").append(r.getDoctor().getFullName()).append("\n");
                    sb.append("  * **Chẩn đoán**: **").append(r.getDiagnosis()).append("**\n");
                    if (r.getPrescribedMedicines() != null && !r.getPrescribedMedicines().isEmpty()) {
                        sb.append("  * **Thuốc kê**: ");
                        String meds = r.getPrescribedMedicines().stream()
                                .map(pm -> pm.getMedicine().getName() + " (" + pm.getQuantity() + " " + pm.getMedicine().getUnit() + ")")
                                .collect(Collectors.joining(", "));
                        sb.append(meds).append("\n");
                    }
                }
                sb.append("\nBạn có thể chọn mục **Hồ sơ bệnh án** ở Sidebar để tải xuống file tài liệu xét nghiệm hoặc X-quang đính kèm.");
            }
        } else if (query.contains("thuốc") || query.contains("đơn thuốc") || query.contains("uống thuốc")) {
            if (myRecords.isEmpty()) {
                sb.append("bạn chưa có đơn thuốc nào được kê trước đây.");
            } else {
                sb.append("dưới đây là hướng dẫn sử dụng các loại thuốc bạn đã được kê trong đợt khám gần nhất:\n\n");
                MedicalRecord latest = myRecords.get(myRecords.size() - 1);
                if (latest.getPrescribedMedicines() == null || latest.getPrescribedMedicines().isEmpty()) {
                    sb.append("Hồ sơ khám gần nhất không có thuốc kê toa.");
                } else {
                    sb.append("Đơn thuốc khám ngày ").append(latest.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append(":\n");
                    for (PrescribedMedicine pm : latest.getPrescribedMedicines()) {
                        sb.append("* 💊 **").append(pm.getMedicine().getName()).append("** (Số lượng: ").append(pm.getQuantity()).append(" ").append(pm.getMedicine().getUnit()).append(")\n");
                        sb.append("  * *Hướng dẫn*: ").append(pm.getInstruction() != null ? pm.getInstruction() : "Uống theo chỉ dẫn chung của bác sĩ.").append("\n");
                    }
                }
            }
        } else if (query.contains("bác sĩ") || query.contains("tìm bác sĩ") || query.contains("chuyên gia")) {
            sb.append("phòng khám của chúng tôi có đội ngũ bác sĩ chuyên khoa giàu kinh nghiệm:\n\n");
            sb.append("* 👨‍⚕️ **BS Nguyễn Văn An**: Chuyên khoa Nội tổng quát, hô hấp (Bác sĩ phụ trách chính).\n");
            sb.append("* 👨‍⚕️ **BS Trần Minh Đức**: Chuyên khoa Tiêu hóa, Dạ dày tá tràng.\n");
            sb.append("* 👩‍⚕️ **BS Lê Thu Hà**: Chuyên khoa Da liễu, Nhãn khoa.\n\n");
            sb.append("Bạn có thể vào mục **Tìm bác sĩ** để xem điểm đánh giá (sao) của từng bác sĩ và bấm đặt lịch trực tiếp.");
        } else {
            sb.append("tôi có thể giúp gì cho bạn hôm nay?\n\n");
            sb.append("Bạn có thể hỏi tôi các câu hỏi như:\n");
            sb.append("1. **\"Xem lịch khám của tôi\"**: Kiểm tra các lịch hẹn khám sắp tới hoặc lịch sử khám.\n");
            sb.append("2. **\"Xem bệnh án của tôi\"**: Tra cứu kết quả chẩn đoán gần đây.\n");
            sb.append("3. **\"Hướng dẫn uống thuốc\"**: Xem chi tiết cách dùng các thuốc đã kê toa.\n");
            sb.append("4. **\"Danh sách bác sĩ\"**: Xem thông tin các bác sĩ chuyên khoa tại phòng khám.");
        }
        return sb.toString();
    }
}
