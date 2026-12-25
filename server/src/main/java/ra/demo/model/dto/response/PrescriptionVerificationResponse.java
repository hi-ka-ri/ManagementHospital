package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Privacy-safe public prescription verification payload (for QR scan at pharmacies).
 * Strictly hides sensitive PII (phone, CCCD, email) and private clinical notes/diagnosis.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrescriptionVerificationResponse {
    private boolean valid;
    private String prescriptionCode;
    private String clinicName;
    private String doctorName;
    private String doctorDegree;
    private String specialtyName;
    private String patientCode;
    private String maskedPatientName;
    private LocalDateTime issuedAt;
    private LocalDate followUpDate;
    private List<VerifiedMedicineItem> medicines;
    private String privacyNotice;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VerifiedMedicineItem {
        private String medicineName;
        private String unit;
        private int quantity;
        private String instruction;
    }
}
