package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.BookingType;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.InvoiceType;
import ra.demo.model.enums.PaymentGateway;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicBookingResponse {
    private Long appointmentId;
    private String bookingCode;
    private String invoiceCode;
    private InvoiceType invoiceType;
    private Long medicalRecordId;
    private AppointmentStatus appointmentStatus;
    private InvoiceStatus invoiceStatus;
    private BookingType bookingType;
    private PaymentMethod paymentMethod;
    private PaymentGateway paymentGateway;
    private String gatewayTxnRef;
    private Double consultationFee;
    private Double medicineFee;
    private Double amount;
    private Long specialtyId;
    private String specialtyName;
    private String roomNumber;
    private Long doctorId;
    private String doctorName;
    private LocalDateTime appointmentTime;
    private LocalDateTime paymentExpiresAt;
    private String qrPayload;
    private String transferContent;
    private String guestFullName;
    private String guestPhone;
    private String guestCccd;
    private LocalDate guestDateOfBirth;
    private String guestGender;
    private String guestEmail;
    private String symptomDescription;
    private LocalDateTime paidAt;
    private String confirmedByName;
    private ProvisionedAccountResponse provisionedAccount;
    private String notice;
}
