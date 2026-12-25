package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalRecordResponse {
    private Long id;
    private Long appointmentId;
    private Long patientId;
    private String patientName;
    private Long doctorId;
    private String doctorName;
    private String diagnosis;
    private String bloodPressure;
    private Integer heartRate;
    private Double temperature;
    private Integer spo2;
    private Double weightKg;
    private String doctorReview;
    private String doctorAdvice;
    private LocalDate followUpDate;
    private String prescriptionCode;
    private List<PrescribedMedicineResponse> medicines;
    private List<LabResultResponse> labResults;
    private String symptomDescription;
    private String fileUrl;
    private LocalDateTime createdAt;
}
