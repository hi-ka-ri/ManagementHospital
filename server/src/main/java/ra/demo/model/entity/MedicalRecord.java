package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    private Appointment appointment;

    @ManyToOne(optional = false)
    private User doctor;

    @ManyToOne(optional = false)
    private User patient;

    @Column(length = 2000)
    private String diagnosis;

    @Column(name = "blood_pressure", length = 30)
    private String bloodPressure;

    @Column(name = "heart_rate")
    private Integer heartRate;

    @Column(name = "temperature")
    private Double temperature;

    @Column(name = "spo2")
    private Integer spo2;

    @Column(name = "weight_kg")
    private Double weightKg;

    @Column(name = "doctor_review", length = 3000)
    private String doctorReview;

    @Column(name = "doctor_advice", length = 2000)
    private String doctorAdvice;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "prescription_code", unique = true, length = 40)
    private String prescriptionCode;

    @Builder.Default
    @OneToMany(mappedBy = "medicalRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PrescribedMedicine> prescribedMedicines = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "medicalRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LabResult> labResults = new ArrayList<>();

    private String fileUrl;
    private LocalDateTime createdAt;
}
