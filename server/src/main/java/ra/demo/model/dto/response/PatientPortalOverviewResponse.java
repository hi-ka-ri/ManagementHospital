package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientPortalOverviewResponse {
    private String patientCode;
    private String fullName;
    private String username;
    private String phone;
    private String cccd;
    private LocalDate dateOfBirth;
    private String gender;
    private String email;
    private String allergies;
    private String chronicConditions;
    private List<VisitItem> visits;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VisitItem {
        private Long appointmentId;
        private String bookingCode;
        private LocalDateTime appointmentTime;
        private AppointmentStatus appointmentStatus;
        private String specialtyName;
        private String roomNumber;
        private String doctorName;
        private String symptomDescription;
        private String invoiceCode;
        private Double invoiceAmount;
        private InvoiceStatus invoiceStatus;
        private PaymentMethod paymentMethod;
        private LocalDateTime paidAt;
        private String medicineInvoiceCode;
        private Double medicineInvoiceAmount;
        private InvoiceStatus medicineInvoiceStatus;
        private LocalDateTime medicineInvoicePaidAt;
        private MedicalRecordResponse medicalRecord;
    }
}
