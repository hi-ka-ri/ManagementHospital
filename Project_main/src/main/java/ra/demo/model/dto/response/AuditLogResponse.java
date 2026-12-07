package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogResponse {
    private Long id;
    private String action;
    private String performedBy;
    private String entityType;
    private Long entityId;
    private String detail;
    private LocalDateTime createdAt;
}
