package ra.demo.model.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryAlertsResponse {
    private int expiredCount;
    private int expiring30DaysCount;
    private int expiring60DaysCount;
    private int lowStockCount;
    private List<MedicineBatchResponse> expiredBatches;
    private List<MedicineBatchResponse> expiringIn30Days;
    private List<MedicineBatchResponse> expiringIn60Days;
    private List<LowStockItem> lowStockMedicines;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LowStockItem {
        private Long medicineId;
        private String medicineName;
        private String unit;
        private int currentStock;
        private int minStock;
    }
}
