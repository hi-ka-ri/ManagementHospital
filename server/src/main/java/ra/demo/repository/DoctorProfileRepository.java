package ra.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.DoctorProfile;

import java.util.List;
import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {
    @EntityGraph(attributePaths = {"user", "specialty"})
    List<DoctorProfile> findAllByUserActiveTrueOrderByUserFullNameAsc();

    @EntityGraph(attributePaths = {"user", "specialty"})
    List<DoctorProfile> findBySpecialtyIdAndUserActiveTrueOrderByUserFullNameAsc(Long specialtyId);

    @EntityGraph(attributePaths = {"user", "specialty"})
    Optional<DoctorProfile> findByUserId(Long userId);
}
