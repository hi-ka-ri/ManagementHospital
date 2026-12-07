package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Hành động thực hiện: CREATE_USER, DELETE_APPOINTMENT, RESET_PASSWORD, ... */
    @Column(nullable = false, length = 100)
    private String action;

    /** Username người thực hiện */
    @Column(nullable = false, length = 100)
    private String performedBy;

    /** Loại đối tượng: USER, APPOINTMENT, MEDICAL_RECORD, REVIEW */
    @Column(length = 50)
    private String entityType;

    /** ID của đối tượng bị tác động */
    private Long entityId;

    /** Mô tả chi tiết hành động */
    @Column(length = 500)
    private String detail;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
