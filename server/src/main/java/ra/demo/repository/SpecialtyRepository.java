package ra.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.Specialty;

import java.util.List;
import java.util.Optional;

public interface SpecialtyRepository extends JpaRepository<Specialty, Long> {
    List<Specialty> findByActiveTrueOrderByNameAsc();

    Optional<Specialty> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);
}
