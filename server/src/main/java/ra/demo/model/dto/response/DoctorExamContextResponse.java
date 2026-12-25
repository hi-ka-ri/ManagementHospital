package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorExamContextResponse {
    private Long appointmentId;
    private String bookingCode;
    private Long patientId;
    private String patientCode;
    private String patientName;
    private String phone;
    private LocalDate dateOfBirth;
    private String gender;
    private String allergies;
    private String chronicConditions;
    private String currentSymptoms;
    /** Existing medical record for this appointment (if already examined & updating) */
    private MedicalRecordResponse currentRecord;
    /** Patient visit history ordered newest first */
    private List<MedicalRecordResponse> timeline;
}
