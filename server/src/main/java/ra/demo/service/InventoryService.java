package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.MedicineBatchImportRequest;
import ra.demo.model.dto.request.SupplierRequest;
import ra.demo.model.dto.response.InventoryAlertsResponse;
import ra.demo.model.dto.response.MedicineBatchResponse;
import ra.demo.model.dto.response.StockTransactionResponse;
import ra.demo.model.entity.Medicine;
import ra.demo.model.entity.MedicineBatch;
import ra.demo.model.entity.StockTransaction;
import ra.demo.model.entity.Supplier;
import ra.demo.model.enums.BatchStatus;
import ra.demo.model.enums.StockTransactionType;
import ra.demo.repository.MedicineBatchRepository;
import ra.demo.repository.MedicineRepository;
import ra.demo.repository.StockTransactionRepository;
import ra.demo.repository.SupplierRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final SupplierRepository supplierRepository;
    private final MedicineRepository medicineRepository;
    private final MedicineBatchRepository batchRepository;
    private final StockTransactionRepository transactionRepository;
    private final AuditLogService auditLogService;

    // ===== SUPPLIERS =====

    @Transactional(readOnly = true)
    public List<Supplier> listSuppliers() {
        return supplierRepository.findAllByOrderByNameAsc();
    }

    @Transactional
    public Supplier createSupplier(SupplierRequest req, String actor) {
        String name = req.getName().trim();
        if (supplierRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Nhà cung cấp '" + name + "' đã tồn tại");
        }
        Supplier saved = supplierRepository.save(Supplier.builder()
                .name(name)
                .phone(trimOrNull(req.getPhone()))
                .email(trimOrNull(req.getEmail()))
                .address(trimOrNull(req.getAddress()))
                .active(req.isActive())
                .createdAt(LocalDateTime.now())
                .build());
        auditLogService.log("CREATE_SUPPLIER", actor, "Supplier", saved.getId(), "Thêm nhà cung cấp " + saved.getName());
        return saved;
    }

    @Transactional
    public Supplier updateSupplier(Long id, SupplierRequest req, String actor) {
        Supplier existing = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp"));
        String name = req.getName().trim();
        if (!existing.getName().equalsIgnoreCase(name) && supplierRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Tên nhà cung cấp '" + name + "' đã tồn tại");
        }
        existing.setName(name);
        existing.setPhone(trimOrNull(req.getPhone()));
        existing.setEmail(trimOrNull(req.getEmail()));
        existing.setAddress(trimOrNull(req.getAddress()));
        existing.setActive(req.isActive());
        Supplier saved = supplierRepository.save(existing);
        auditLogService.log("UPDATE_SUPPLIER", actor, "Supplier", saved.getId(), "Cập nhật nhà cung cấp " + saved.getName());
        return saved;
    }

    // ===== BATCH IMPORT / LIST / DISPOSE =====

    @Transactional(readOnly = true)
    public List<MedicineBatchResponse> listBatches(Long medicineId) {
        List<MedicineBatch> batches = medicineId != null
                ? batchRepository.findByMedicineIdOrderByExpiryDateAsc(medicineId)
                : batchRepository.findAllByOrderByExpiryDateAsc();
        LocalDate today = LocalDate.now();
        return batches.stream().map(b -> toBatchResponse(b, today)).collect(Collectors.toList());
    }

    @Transactional
    public MedicineBatchResponse importBatch(MedicineBatchImportRequest req, String actor) {
        Medicine medicine = medicineRepository.findById(req.getMedicineId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thuốc với ID: " + req.getMedicineId()));

        Supplier supplier = null;
        if (req.getSupplierId() != null) {
            supplier = supplierRepository.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp"));
        }

        String batchNo = req.getBatchNumber().trim().toUpperCase();
        if (batchRepository.existsByMedicineIdAndBatchNumberIgnoreCase(medicine.getId(), batchNo)) {
            throw new ConflictException("Số lô '" + batchNo + "' đã tồn tại cho thuốc " + medicine.getName());
        }

        LocalDate today = LocalDate.now();
        if (!req.getExpiryDate().isAfter(req.getManufactureDate())) {
            throw new ApiException("Hạn sử dụng phải lớn hơn ngày sản xuất");
        }
        if (!req.getExpiryDate().isAfter(today)) {
            throw new ApiException("Không thể nhập lô thuốc đã hết hạn sử dụng");
        }

        boolean hadBatchesBefore = batchRepository.existsByMedicineId(medicine.getId());

        MedicineBatch batch = batchRepository.save(MedicineBatch.builder()
                .medicine(medicine)
                .supplier(supplier)
                .batchNumber(batchNo)
                .manufactureDate(req.getManufactureDate())
                .expiryDate(req.getExpiryDate())
                .quantityInitial(req.getQuantity())
                .quantityRemaining(req.getQuantity())
                .unitCost(req.getUnitCost())
                .status(BatchStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build());

        if (hadBatchesBefore) {
            int available = batchRepository.sumAvailableNonExpiredStock(medicine.getId(), today);
            medicine.setQuantity(available);
        } else {
            medicine.setQuantity(medicine.getQuantity() + req.getQuantity());
        }
        medicineRepository.save(medicine);

        transactionRepository.save(StockTransaction.builder()
                .medicine(medicine)
                .batch(batch)
                .transactionType(StockTransactionType.IMPORT)
                .quantity(req.getQuantity())
                .referenceType("BATCH_IMPORT")
                .referenceId(batch.getId())
                .note(req.getNote() != null && !req.getNote().isBlank()
                        ? req.getNote().trim()
                        : ("Nhập lô " + batchNo + (supplier != null ? " từ " + supplier.getName() : "")))
                .performedBy(actor)
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.log("IMPORT_MEDICINE_BATCH", actor, "MedicineBatch", batch.getId(),
                "Nhập " + req.getQuantity() + " " + medicine.getUnit() + " " + medicine.getName() + " (Lô " + batchNo + ")");

        return toBatchResponse(batch, today);
    }

    @Transactional
    public MedicineBatchResponse disposeBatch(Long batchId, String reason, String actor) {
        MedicineBatch batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lô thuốc"));
        if (batch.getStatus() == BatchStatus.DISPOSED) {
            throw new ApiException("Lô thuốc này đã được hủy trước đó");
        }
        if (batch.getQuantityRemaining() <= 0) {
            throw new ApiException("Lô thuốc đã hết số lượng tồn, không cần hủy");
        }

        int disposedQty = batch.getQuantityRemaining();
        batch.setQuantityRemaining(0);
        batch.setStatus(BatchStatus.DISPOSED);
        batchRepository.save(batch);

        Medicine medicine = batch.getMedicine();
        LocalDate today = LocalDate.now();
        int available = batchRepository.sumAvailableNonExpiredStock(medicine.getId(), today);
        medicine.setQuantity(available);
        medicineRepository.save(medicine);

        String note = reason != null && !reason.isBlank()
                ? reason.trim()
                : ("Hủy lô " + batch.getBatchNumber() + " (HSD: " + batch.getExpiryDate() + ")");

        transactionRepository.save(StockTransaction.builder()
                .medicine(medicine)
                .batch(batch)
                .transactionType(StockTransactionType.DISPOSE)
                .quantity(disposedQty)
                .referenceType("DISPOSAL")
                .referenceId(batch.getId())
                .note(note)
                .performedBy(actor)
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.log("DISPOSE_MEDICINE_BATCH", actor, "MedicineBatch", batch.getId(),
                "Hủy " + disposedQty + " " + medicine.getUnit() + " thuốc " + medicine.getName() + " (Lô " + batch.getBatchNumber() + ")");

        return toBatchResponse(batch, today);
    }

    // ===== FEFO DEDUCTION & RETURN FOR PRESCRIPTIONS =====

    /**
     * Deducts stock strictly using FEFO (First-Expired, First-Out) across non-expired ACTIVE batches,
     * blocking any expired batch. Falls back cleanly to legacy medicine.quantity when no batches exist yet.
     */
    @Transactional
    public void deductStockFefo(Medicine medicine, int requestedQty, String referenceType, Long referenceId, String actor) {
        if (requestedQty <= 0) {
            throw new ApiException("Số lượng xuất thuốc phải lớn hơn 0");
        }

        LocalDate today = LocalDate.now();
        boolean hasBatches = batchRepository.existsByMedicineId(medicine.getId());

        if (!hasBatches) {
            if (medicine.getQuantity() < requestedQty) {
                throw new ApiException("Số lượng thuốc '" + medicine.getName()
                        + "' trong kho không đủ (Còn lại: " + medicine.getQuantity() + " " + medicine.getUnit() + ")");
            }
            medicine.setQuantity(medicine.getQuantity() - requestedQty);
            medicineRepository.save(medicine);
            transactionRepository.save(StockTransaction.builder()
                    .medicine(medicine)
                    .batch(null)
                    .transactionType(StockTransactionType.EXPORT_PRESCRIPTION)
                    .quantity(requestedQty)
                    .referenceType(referenceType)
                    .referenceId(referenceId)
                    .note("Xuất thuốc theo đơn")
                    .performedBy(actor)
                    .createdAt(LocalDateTime.now())
                    .build());
            return;
        }

        // Automatically mark any past-expiry active batches as EXPIRED so they can never be dispensed
        List<MedicineBatch> allMedicineBatches = batchRepository.findByMedicineIdOrderByExpiryDateAsc(medicine.getId());
        for (MedicineBatch b : allMedicineBatches) {
            if (b.getStatus() == BatchStatus.ACTIVE && !b.getExpiryDate().isAfter(today)) {
                b.setStatus(BatchStatus.EXPIRED);
                batchRepository.save(b);
            }
        }

        List<MedicineBatch> fefoBatches = batchRepository.findFefoAvailableBatchesForUpdate(
                medicine.getId(), BatchStatus.ACTIVE, today
        );
        int totalAvailable = fefoBatches.stream().mapToInt(MedicineBatch::getQuantityRemaining).sum();
        if (totalAvailable < requestedQty) {
            throw new ApiException("Thuốc '" + medicine.getName()
                    + "' không đủ số lượng còn hạn sử dụng để xuất FEFO (Khả dụng còn hạn: "
                    + totalAvailable + " " + medicine.getUnit() + ", yêu cầu: " + requestedQty + ")");
        }

        int remaining = requestedQty;
        for (MedicineBatch batch : fefoBatches) {
            if (remaining <= 0) break;
            int take = Math.min(batch.getQuantityRemaining(), remaining);
            batch.setQuantityRemaining(batch.getQuantityRemaining() - take);
            if (batch.getQuantityRemaining() == 0) {
                batch.setStatus(BatchStatus.DEPLETED);
            }
            batchRepository.save(batch);

            transactionRepository.save(StockTransaction.builder()
                    .medicine(medicine)
                    .batch(batch)
                    .transactionType(StockTransactionType.EXPORT_PRESCRIPTION)
                    .quantity(take)
                    .referenceType(referenceType)
                    .referenceId(referenceId)
                    .note("Xuất FEFO - Lô " + batch.getBatchNumber() + " (HSD: " + batch.getExpiryDate() + ")")
                    .performedBy(actor)
                    .createdAt(LocalDateTime.now())
                    .build());

            remaining -= take;
        }

        medicine.setQuantity(totalAvailable - requestedQty);
        medicineRepository.save(medicine);
    }

    @Transactional
    public void returnStockFromPrescription(Medicine medicine, int qty, String referenceType, Long referenceId, String actor) {
        if (qty <= 0) return;

        LocalDate today = LocalDate.now();
        boolean hasBatches = batchRepository.existsByMedicineId(medicine.getId());
        MedicineBatch targetBatch = null;
        if (hasBatches) {
            List<MedicineBatch> candidates = batchRepository.findByMedicineIdOrderByExpiryDateAsc(medicine.getId()).stream()
                    .filter(b -> (b.getStatus() == BatchStatus.ACTIVE || b.getStatus() == BatchStatus.DEPLETED)
                            && b.getExpiryDate().isAfter(today))
                    .collect(Collectors.toList());
            if (!candidates.isEmpty()) {
                targetBatch = candidates.get(candidates.size() - 1);
                targetBatch.setQuantityRemaining(targetBatch.getQuantityRemaining() + qty);
                targetBatch.setStatus(BatchStatus.ACTIVE);
                batchRepository.save(targetBatch);
                medicine.setQuantity(batchRepository.sumAvailableNonExpiredStock(medicine.getId(), today));
            } else {
                medicine.setQuantity(medicine.getQuantity() + qty);
            }
        } else {
            medicine.setQuantity(medicine.getQuantity() + qty);
        }
        medicineRepository.save(medicine);

        transactionRepository.save(StockTransaction.builder()
                .medicine(medicine)
                .batch(targetBatch)
                .transactionType(StockTransactionType.RETURN_PRESCRIPTION)
                .quantity(qty)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .note("Hoàn kho do cập nhật đơn thuốc")
                .performedBy(actor)
                .createdAt(LocalDateTime.now())
                .build());
    }

    // ===== ALERTS & TRANSACTIONS =====

    @Transactional(readOnly = true)
    public InventoryAlertsResponse getAlerts() {
        LocalDate today = LocalDate.now();
        LocalDate in30 = today.plusDays(30);
        LocalDate in60 = today.plusDays(60);

        List<MedicineBatch> allBatches = batchRepository.findAllByOrderByExpiryDateAsc();
        List<MedicineBatchResponse> expired = new ArrayList<>();
        List<MedicineBatchResponse> expiring30 = new ArrayList<>();
        List<MedicineBatchResponse> expiring60 = new ArrayList<>();

        for (MedicineBatch b : allBatches) {
            if (b.getQuantityRemaining() <= 0 || b.getStatus() == BatchStatus.DISPOSED || b.getStatus() == BatchStatus.DEPLETED) {
                continue;
            }
            MedicineBatchResponse dto = toBatchResponse(b, today);
            if (!b.getExpiryDate().isAfter(today)) {
                expired.add(dto);
            } else if (!b.getExpiryDate().isAfter(in30)) {
                expiring30.add(dto);
            } else if (!b.getExpiryDate().isAfter(in60)) {
                expiring60.add(dto);
            }
        }

        List<InventoryAlertsResponse.LowStockItem> lowStock = medicineRepository.findBelowMinStock().stream()
                .map(m -> InventoryAlertsResponse.LowStockItem.builder()
                        .medicineId(m.getId())
                        .medicineName(m.getName())
                        .unit(m.getUnit())
                        .currentStock(m.getQuantity())
                        .minStock(m.getMinStock())
                        .build())
                .collect(Collectors.toList());

        return InventoryAlertsResponse.builder()
                .expiredCount(expired.size())
                .expiring30DaysCount(expiring30.size())
                .expiring60DaysCount(expiring60.size())
                .lowStockCount(lowStock.size())
                .expiredBatches(expired)
                .expiringIn30Days(expiring30)
                .expiringIn60Days(expiring60)
                .lowStockMedicines(lowStock)
                .build();
    }

    /**
     * Marks all ACTIVE batches whose expiryDate <= today as EXPIRED and recalculates affected medicine stock.
     */
    @Transactional
    public int syncExpiredBatches() {
        LocalDate today = LocalDate.now();
        List<MedicineBatch> expiredCandidates = batchRepository.findExpiringOrExpiredBatches(today);
        int updated = 0;
        java.util.Set<Long> affectedMedicineIds = new java.util.HashSet<>();
        for (MedicineBatch b : expiredCandidates) {
            if (b.getStatus() == BatchStatus.ACTIVE && !b.getExpiryDate().isAfter(today)) {
                b.setStatus(BatchStatus.EXPIRED);
                batchRepository.save(b);
                affectedMedicineIds.add(b.getMedicine().getId());
                updated++;
            }
        }
        for (Long medId : affectedMedicineIds) {
            medicineRepository.findById(medId).ifPresent(med -> {
                med.setQuantity(batchRepository.sumAvailableNonExpiredStock(medId, today));
                medicineRepository.save(med);
            });
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public List<StockTransactionResponse> getTransactions(Long medicineId) {
        List<StockTransaction> txs = medicineId != null
                ? transactionRepository.findTop100ByMedicineIdOrderByCreatedAtDesc(medicineId)
                : transactionRepository.findTop100ByOrderByCreatedAtDesc();
        return txs.stream().map(tx -> StockTransactionResponse.builder()
                .id(tx.getId())
                .medicineId(tx.getMedicine().getId())
                .medicineName(tx.getMedicine().getName())
                .medicineUnit(tx.getMedicine().getUnit())
                .batchId(tx.getBatch() != null ? tx.getBatch().getId() : null)
                .batchNumber(tx.getBatch() != null ? tx.getBatch().getBatchNumber() : null)
                .transactionType(tx.getTransactionType())
                .quantity(tx.getQuantity())
                .referenceType(tx.getReferenceType())
                .referenceId(tx.getReferenceId())
                .note(tx.getNote())
                .performedBy(tx.getPerformedBy())
                .createdAt(tx.getCreatedAt())
                .build()).collect(Collectors.toList());
    }

    private MedicineBatchResponse toBatchResponse(MedicineBatch b, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, b.getExpiryDate());
        BatchStatus effectiveStatus = b.getStatus();
        if (effectiveStatus == BatchStatus.ACTIVE && days <= 0) {
            effectiveStatus = BatchStatus.EXPIRED;
        }
        String alertLevel;
        if (b.getStatus() == BatchStatus.DISPOSED || b.getStatus() == BatchStatus.DEPLETED) {
            alertLevel = "OK";
        } else if (days <= 0) {
            alertLevel = "EXPIRED";
        } else if (days <= 30) {
            alertLevel = "WARNING_30";
        } else if (days <= 60) {
            alertLevel = "WARNING_60";
        } else {
            alertLevel = "OK";
        }
        return MedicineBatchResponse.builder()
                .id(b.getId())
                .medicineId(b.getMedicine().getId())
                .medicineName(b.getMedicine().getName())
                .medicineUnit(b.getMedicine().getUnit())
                .supplierId(b.getSupplier() != null ? b.getSupplier().getId() : null)
                .supplierName(b.getSupplier() != null ? b.getSupplier().getName() : null)
                .batchNumber(b.getBatchNumber())
                .manufactureDate(b.getManufactureDate())
                .expiryDate(b.getExpiryDate())
                .quantityInitial(b.getQuantityInitial())
                .quantityRemaining(b.getQuantityRemaining())
                .unitCost(b.getUnitCost())
                .status(effectiveStatus)
                .daysUntilExpiry(days)
                .expiryAlertLevel(alertLevel)
                .createdAt(b.getCreatedAt())
                .build();
    }

    private String trimOrNull(String val) {
        return (val != null && !val.isBlank()) ? val.trim() : null;
    }
}
