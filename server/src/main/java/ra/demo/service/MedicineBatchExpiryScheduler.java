package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class MedicineBatchExpiryScheduler {

    private final InventoryService inventoryService;

    /**
     * Runs daily at 00:05 to mark expired medicine batches as EXPIRED and synchronize non-expired stock.
     */
    @Scheduled(cron = "0 5 0 * * *")
    public void runDailyExpirySync() {
        int count = inventoryService.syncExpiredBatches();
        if (count > 0) {
            log.info("Marked {} expired medicine batch(es) as EXPIRED and synchronized available stock.", count);
        }
    }
}
