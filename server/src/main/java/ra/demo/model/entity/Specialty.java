package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "specialties")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Specialty {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(name = "room_number", nullable = false, length = 50)
    private String roomNumber;

    @Column(length = 1000)
    private String description;

    @Column(name = "common_symptoms", length = 1500)
    private String commonSymptoms;

    @Column(name = "triage_guidance", length = 1500)
    private String triageGuidance;

    @Column(name = "consultation_fee", nullable = false)
    private Double consultationFee;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;
}
