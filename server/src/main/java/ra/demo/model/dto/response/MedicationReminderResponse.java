package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicationReminderResponse {
    private Long id;
    private Long patientId;
    private String patientName;
    private Long medicalRecordId;
    private String medicineName;
    private String dosageInstruction;
    private String reminderTimes;
    private boolean chronic;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean active;
    private String createdBy;
    private LocalDateTime createdAt;
}
