package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.BookingType;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentResponse {
    private Long id;
    private String bookingCode;
    private Long patientId;
    private String patientName;
    private String patientPhone;
    private Long doctorId;
    private String doctorName;
    private Long specialtyId;
    private String specialtyName;
    private String roomNumber;
    private LocalDateTime appointmentTime;
    private AppointmentStatus status;
    private BookingType bookingType;
    private PaymentMethod paymentMethod;
    private LocalDateTime paymentExpiresAt;
    private String symptomDescription;
}
