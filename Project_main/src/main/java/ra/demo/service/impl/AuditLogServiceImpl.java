package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.response.AuditLogResponse;
import ra.demo.model.entity.AuditLog;
import ra.demo.repository.AuditLogRepository;
import ra.demo.service.AuditLogService;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository repo;

    @Override
    @Async  // Ghi log bất đồng bộ để không ảnh hưởng hiệu năng
    public void log(String action, String performedBy, String entityType, Long entityId, String detail) {
        repo.save(AuditLog.builder()
                .action(action)
                .performedBy(performedBy)
                .entityType(entityType)
                .entityId(entityId)
                .detail(detail)
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Override
    public Page<AuditLogResponse> findAll(Pageable pageable) {
        return repo.findAll(pageable).map(ResponseMapper::toAuditLog);
    }

    @Override
    public Page<AuditLogResponse> findByPerformedBy(String username, Pageable pageable) {
        return repo.findByPerformedBy(username, pageable).map(ResponseMapper::toAuditLog);
    }

    @Override
    public Page<AuditLogResponse> findByEntityType(String entityType, Pageable pageable) {
        return repo.findByEntityType(entityType, pageable).map(ResponseMapper::toAuditLog);
    }

    @Override
    public Page<AuditLogResponse> findByAction(String action, Pageable pageable) {
        return repo.findByActionContainingIgnoreCase(action, pageable).map(ResponseMapper::toAuditLog);
    }
}
