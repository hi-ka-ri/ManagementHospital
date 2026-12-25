package ra.demo.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicationReminderRequest {
    private Long medicalRecordId;

    @NotBlank(message = "Tên thuốc cần nhắc là bắt buộc")
    @Size(max = 255)
    private String medicineName;

    @NotBlank(message = "Hướng dẫn liều dùng là bắt buộc")
    @Size(max = 500)
    private String dosageInstruction;

    /** Các khung giờ nhắc trong ngày, cách nhau dấu phẩy (VD: "07:30,19:30") */
    @NotBlank(message = "Vui lòng chọn ít nhất một khung giờ nhắc uống thuốc (VD: 07:30,19:30)")
    @Size(max = 100)
    private String reminderTimes;

    @Builder.Default
    private boolean chronic = true;

    @NotNull(message = "Ngày bắt đầu là bắt buộc")
    private LocalDate startDate;

    /** Để trống nếu uống duy trì hàng ngày cho bệnh mãn tính */
    private LocalDate endDate;

    @Builder.Default
    private boolean active = true;
}
