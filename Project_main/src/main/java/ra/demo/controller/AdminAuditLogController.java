package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AuditLogResponse;
import ra.demo.service.AuditLogService;

/**
 * AdminAuditLogController — Cho phép Admin xem và lọc audit log hệ thống.
 *
 * GET /api/v1/admin/audit-logs                    — Tất cả log (phân trang, mới nhất trước)
 * GET /api/v1/admin/audit-logs/by-user?username=  — Lọc theo người thực hiện
 * GET /api/v1/admin/audit-logs/by-entity?type=    — Lọc theo loại entity
 * GET /api/v1/admin/audit-logs/by-action?action=  — Lọc theo loại hành động
 */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AuditLogService auditLogService;

    /** Xem toàn bộ audit log, sắp xếp mới nhất trước */
    @GetMapping
    public ResponseEntity<ApiDataResponse<Page<AuditLogResponse>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy audit log thành công",
                auditLogService.findAll(
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Lọc theo username người thực hiện hành động */
    @GetMapping("/by-user")
    public ResponseEntity<ApiDataResponse<Page<AuditLogResponse>>> byUser(
            @RequestParam String username,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lọc audit log theo user thành công",
                auditLogService.findByPerformedBy(username,
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Lọc theo loại entity: USER, APPOINTMENT, MEDICAL_RECORD, REVIEW */
    @GetMapping("/by-entity")
    public ResponseEntity<ApiDataResponse<Page<AuditLogResponse>>> byEntity(
            @RequestParam String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lọc audit log theo entity thành công",
                auditLogService.findByEntityType(entityType,
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Lọc theo loại hành động: CREATE_USER, DELETE_APPOINTMENT, RESET_PASSWORD, ... */
    @GetMapping("/by-action")
    public ResponseEntity<ApiDataResponse<Page<AuditLogResponse>>> byAction(
            @RequestParam String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lọc audit log theo action thành công",
                auditLogService.findByAction(action,
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }
}
