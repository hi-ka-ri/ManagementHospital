package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "doctor_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    @Column(length = 100)
    private String degree;

    @Builder.Default
    @Column(name = "experience_years", nullable = false)
    private int experienceYears = 0;

    @Column(length = 1500)
    private String bio;

    @Column(name = "room_number", length = 50)
    private String roomNumber;

    @Column(name = "consultation_fee")
    private Double consultationFee;

    public String resolveRoomNumber() {
        if (roomNumber != null && !roomNumber.isBlank()) {
            return roomNumber;
        }
        return specialty != null ? specialty.getRoomNumber() : null;
    }

    public Double resolveConsultationFee() {
        if (consultationFee != null && consultationFee > 0) {
            return consultationFee;
        }
        return specialty != null ? specialty.getConsultationFee() : 200000.0;
    }
}
