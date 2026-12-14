package ra.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.PatientProfile;

import java.util.Optional;

public interface PatientProfileRepository extends JpaRepository<PatientProfile, Long> {
    Optional<PatientProfile> findByUserId(Long userId);

    Optional<PatientProfile> findByPhone(String phone);

    Optional<PatientProfile> findByCccd(String cccd);

    boolean existsByPatientCode(String patientCode);
}
