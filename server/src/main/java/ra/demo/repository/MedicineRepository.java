package ra.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ra.demo.model.entity.Medicine;

import java.util.List;

@Repository
public interface MedicineRepository extends JpaRepository<Medicine, Long> {
    boolean existsByName(String name);

    List<Medicine> findByQuantityLessThanEqualOrderByQuantityAsc(int quantity);

    @Query("SELECT m FROM Medicine m WHERE m.quantity <= m.minStock ORDER BY m.quantity ASC")
    List<Medicine> findBelowMinStock();

    @Query("SELECT m FROM Medicine m WHERE :search IS NULL OR LOWER(m.name) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<Medicine> search(@Param("search") String search, Pageable pageable);
}
