package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.StockTransactionType;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransactionResponse {
    private Long id;
    private Long medicineId;
    private String medicineName;
    private String medicineUnit;
    private Long batchId;
    private String batchNumber;
    private StockTransactionType transactionType;
    private int quantity;
    private String referenceType;
    private Long referenceId;
    private String note;
    private String performedBy;
    private LocalDateTime createdAt;
}
