package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.BatchStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicineBatchResponse {
    private Long id;
    private Long medicineId;
    private String medicineName;
    private String medicineUnit;
    private Long supplierId;
    private String supplierName;
    private String batchNumber;
    private LocalDate manufactureDate;
    private LocalDate expiryDate;
    private int quantityInitial;
    private int quantityRemaining;
    private double unitCost;
    private BatchStatus status;
    private long daysUntilExpiry;
    private String expiryAlertLevel; // EXPIRED, WARNING_30, WARNING_60, OK
    private LocalDateTime createdAt;
}
