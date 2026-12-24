package ra.demo.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.MedicineBatch;
import ra.demo.model.enums.BatchStatus;

import java.time.LocalDate;
import java.util.List;

public interface MedicineBatchRepository extends JpaRepository<MedicineBatch, Long> {
    boolean existsByMedicineIdAndBatchNumberIgnoreCase(Long medicineId, String batchNumber);

    boolean existsByMedicineId(Long medicineId);

    @EntityGraph(attributePaths = {"medicine", "supplier"})
    List<MedicineBatch> findByMedicineIdOrderByExpiryDateAsc(Long medicineId);

    @EntityGraph(attributePaths = {"medicine", "supplier"})
    List<MedicineBatch> findAllByOrderByExpiryDateAsc();

    /**
     * FEFO query with PESSIMISTIC_WRITE lock: active, non-expired batches with stock > 0, earliest expiry first.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM MedicineBatch b WHERE b.medicine.id = :medicineId " +
           "AND b.status = :status AND b.quantityRemaining > 0 AND b.expiryDate > :today " +
           "ORDER BY b.expiryDate ASC, b.id ASC")
    List<MedicineBatch> findFefoAvailableBatchesForUpdate(
            @Param("medicineId") Long medicineId,
            @Param("status") BatchStatus status,
            @Param("today") LocalDate today
    );

    @EntityGraph(attributePaths = {"medicine", "supplier"})
    @Query("SELECT b FROM MedicineBatch b WHERE b.status = 'ACTIVE' AND b.quantityRemaining > 0 " +
           "AND b.expiryDate <= :cutoffDate ORDER BY b.expiryDate ASC")
    List<MedicineBatch> findExpiringOrExpiredBatches(@Param("cutoffDate") LocalDate cutoffDate);

    @Query("SELECT COALESCE(SUM(b.quantityRemaining), 0) FROM MedicineBatch b " +
           "WHERE b.medicine.id = :medicineId AND b.status = 'ACTIVE' AND b.expiryDate > :today")
    int sumAvailableNonExpiredStock(@Param("medicineId") Long medicineId, @Param("today") LocalDate today);
}
