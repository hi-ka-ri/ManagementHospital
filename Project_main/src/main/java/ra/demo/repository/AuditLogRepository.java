package ra.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    // Lịch sử theo người thực hiện
    Page<AuditLog> findByPerformedBy(String performedBy, Pageable pageable);

    // Lịch sử theo loại entity
    Page<AuditLog> findByEntityType(String entityType, Pageable pageable);

    // Lịch sử theo action
    Page<AuditLog> findByAction(String action, Pageable pageable);

    // Tìm theo action (không phân biệt chữ hoa/thường, hỗ trợ keyword)
    Page<AuditLog> findByActionContainingIgnoreCase(String action, Pageable pageable);
}
