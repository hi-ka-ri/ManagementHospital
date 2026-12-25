package ra.demo.model.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class DoctorExamRequest {
    @NotBlank(message = "Vui lòng nhập chẩn đoán / kết luận lâm sàng")
    @Size(max = 2000)
    private String diagnosis;

    @Size(max = 30)
    private String bloodPressure;

    @Min(value = 30, message = "Nhịp tim phải trong khoảng 30 - 220 lần/phút")
    @Max(value = 220, message = "Nhịp tim phải trong khoảng 30 - 220 lần/phút")
    private Integer heartRate;

    @DecimalMin(value = "34.0", message = "Thân nhiệt phải trong khoảng 34.0 - 43.0 °C")
    @DecimalMax(value = "43.0", message = "Thân nhiệt phải trong khoảng 34.0 - 43.0 °C")
    private Double temperature;

    @Min(value = 50, message = "SpO2 phải trong khoảng 50 - 100%")
    @Max(value = 100, message = "SpO2 phải trong khoảng 50 - 100%")
    private Integer spo2;

    @DecimalMin(value = "1.0", message = "Cân nặng phải trong khoảng 1 - 300 kg")
    @DecimalMax(value = "300.0", message = "Cân nặng phải trong khoảng 1 - 300 kg")
    private Double weightKg;

    @NotBlank(message = "Vui lòng nhập nhận xét chi tiết của bác sĩ khám")
    @Size(max = 3000)
    private String doctorReview;

    @Size(max = 2000)
    private String doctorAdvice;

    private LocalDate followUpDate;

    @Valid
    private List<PrescribedMedicineRequest> medicines;

    @Valid
    private List<LabResultRequest> labResults;

    @Size(max = 1500)
    private String allergies;

    @Size(max = 1500)
    private String chronicConditions;

    private boolean autoCreateMedicationReminders;

    private boolean chronicMedicationSchedule;

    @Size(max = 100)
    private String medicationReminderTimes;

    private String fileUrl;
}
