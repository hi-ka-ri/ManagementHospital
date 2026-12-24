package ra.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.StockTransaction;

import java.util.List;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {
    @EntityGraph(attributePaths = {"medicine", "batch"})
    List<StockTransaction> findTop100ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"medicine", "batch"})
    List<StockTransaction> findTop100ByMedicineIdOrderByCreatedAtDesc(Long medicineId);
}
