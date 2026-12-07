package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ra.demo.model.dto.response.AuditLogResponse;

public interface AuditLogService {
    /** Ghi một hành động vào audit log */
    void log(String action, String performedBy, String entityType, Long entityId, String detail);

    /** Admin xem toàn bộ audit log (có phân trang, sắp xếp mới nhất trước) */
    Page<AuditLogResponse> findAll(Pageable pageable);

    /** Lọc theo người thực hiện */
    Page<AuditLogResponse> findByPerformedBy(String username, Pageable pageable);

    /** Lọc theo loại entity */
    Page<AuditLogResponse> findByEntityType(String entityType, Pageable pageable);

    /** Lọc theo loại hành động: CREATE_USER, DELETE_APPOINTMENT, RESET_PASSWORD, ... */
    Page<AuditLogResponse> findByAction(String action, Pageable pageable);
}
