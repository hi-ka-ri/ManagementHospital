package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "medication_reminders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicationReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(optional = true)
    @JoinColumn(name = "medical_record_id")
    private MedicalRecord medicalRecord;

    @Column(name = "medicine_name", nullable = false, length = 255)
    private String medicineName;

    @Column(name = "dosage_instruction", nullable = false, length = 500)
    private String dosageInstruction;

    /** Comma-separated HH:mm reminder slots, e.g. "07:30,12:00,19:30" */
    @Column(name = "reminder_times", nullable = false, length = 100)
    private String reminderTimes;

    /** True = ongoing chronic medication reminder; false = short-term course */
    @Column(nullable = false)
    @Builder.Default
    private boolean chronic = true;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Null means ongoing chronic schedule */
    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
