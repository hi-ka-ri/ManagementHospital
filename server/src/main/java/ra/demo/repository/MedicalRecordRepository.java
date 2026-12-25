package ra.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.User;

import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {
    @EntityGraph(attributePaths = {"doctor", "patient", "appointment", "prescribedMedicines", "prescribedMedicines.medicine"})
    Optional<MedicalRecord> findByAppointmentId(Long appointmentId);

    @EntityGraph(attributePaths = {"doctor", "patient", "appointment", "appointment.specialty", "prescribedMedicines", "prescribedMedicines.medicine"})
    Optional<MedicalRecord> findByPrescriptionCode(String prescriptionCode);

    boolean existsByPrescriptionCode(String prescriptionCode);
    Page<MedicalRecord> findByPatient(User patient, Pageable pageable);

    @EntityGraph(attributePaths = {"doctor", "prescribedMedicines", "prescribedMedicines.medicine"})
    List<MedicalRecord> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    @EntityGraph(attributePaths = {"doctor", "patient", "appointment", "appointment.specialty"})
    List<MedicalRecord> findByFollowUpDate(java.time.LocalDate followUpDate);

    Page<MedicalRecord> findByDoctor(User doctor, Pageable pageable);

    boolean existsByAppointment(Appointment appointment);

    // Kiểm tra bệnh án thuộc bác sĩ (dùng để phân quyền sửa)
    boolean existsByIdAndDoctor(Long id, User doctor);

    // Đếm cho dashboard
    long countByDoctor(User doctor);
}


