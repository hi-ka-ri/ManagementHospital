package ra.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.MedicationReminder;

import java.time.LocalDate;
import java.util.List;

public interface MedicationReminderRepository extends JpaRepository<MedicationReminder, Long> {
    @EntityGraph(attributePaths = {"patient"})
    List<MedicationReminder> findByPatientIdOrderByActiveDescCreatedAtDesc(Long patientId);

    @EntityGraph(attributePaths = {"patient"})
    @Query("SELECT r FROM MedicationReminder r WHERE r.active = true " +
           "AND r.startDate <= :today AND (r.endDate IS NULL OR r.endDate >= :today)")
    List<MedicationReminder> findActiveRemindersForDate(@Param("today") LocalDate today);
}
