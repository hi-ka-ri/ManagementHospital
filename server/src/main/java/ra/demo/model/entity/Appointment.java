package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.BookingType;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = true)
    @JoinColumn(name = "patient_id", nullable = true)
    private User patient;

    @ManyToOne(optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private User doctor;

    @ManyToOne(optional = true)
    @JoinColumn(name = "specialty_id")
    private Specialty specialty;

    @Column(name = "booking_code", unique = true, length = 40)
    private String bookingCode;

    @Column(nullable = false)
    private LocalDateTime appointmentTime;

    @Enumerated(EnumType.STRING)
    private AppointmentStatus status;

    @Column(length = 1000)
    private String symptomDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_type")
    private BookingType bookingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method")
    private PaymentMethod paymentMethod;

    @Column(name = "payment_expires_at")
    private LocalDateTime paymentExpiresAt;

    @Column(name = "guest_full_name")
    private String guestFullName;

    @Column(name = "guest_phone", length = 30)
    private String guestPhone;

    @Column(name = "guest_cccd", length = 30)
    private String guestCccd;

    @Column(name = "guest_date_of_birth")
    private LocalDate guestDateOfBirth;

    @Column(name = "guest_gender", length = 20)
    private String guestGender;

    @Column(name = "guest_email")
    private String guestEmail;
}
