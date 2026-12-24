package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.MedicineBatchImportRequest;
import ra.demo.model.dto.request.SupplierRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.InventoryAlertsResponse;
import ra.demo.model.dto.response.MedicineBatchResponse;
import ra.demo.model.dto.response.StockTransactionResponse;
import ra.demo.model.entity.Supplier;
import ra.demo.service.InventoryService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/staff/inventory")
@RequiredArgsConstructor
public class StaffInventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/suppliers")
    public ResponseEntity<ApiDataResponse<List<Supplier>>> listSuppliers() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách nhà cung cấp thành công",
                inventoryService.listSuppliers(),
                200
        ));
    }

    @PostMapping("/suppliers")
    public ResponseEntity<ApiDataResponse<Supplier>> createSupplier(
            @Valid @RequestBody SupplierRequest request,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Thêm nhà cung cấp thành công",
                inventoryService.createSupplier(request, auth.getName()),
                201
        ));
    }

    @PutMapping("/suppliers/{id}")
    public ResponseEntity<ApiDataResponse<Supplier>> updateSupplier(
            @PathVariable Long id,
            @Valid @RequestBody SupplierRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Cập nhật nhà cung cấp thành công",
                inventoryService.updateSupplier(id, request, auth.getName()),
                200
        ));
    }

    @GetMapping("/batches")
    public ResponseEntity<ApiDataResponse<List<MedicineBatchResponse>>> listBatches(
            @RequestParam(required = false) Long medicineId
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách lô thuốc thành công",
                inventoryService.listBatches(medicineId),
                200
        ));
    }

    @PostMapping("/batches/import")
    public ResponseEntity<ApiDataResponse<MedicineBatchResponse>> importBatch(
            @Valid @RequestBody MedicineBatchImportRequest request,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Nhập lô thuốc vào kho thành công",
                inventoryService.importBatch(request, auth.getName()),
                201
        ));
    }

    @PostMapping("/batches/{batchId}/dispose")
    public ResponseEntity<ApiDataResponse<MedicineBatchResponse>> disposeBatch(
            @PathVariable Long batchId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth
    ) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiDataResponse.success(
                "Hủy lô thuốc thành công",
                inventoryService.disposeBatch(batchId, reason, auth.getName()),
                200
        ));
    }

    @GetMapping("/alerts")
    public ResponseEntity<ApiDataResponse<InventoryAlertsResponse>> getAlerts() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy cảnh báo kho thuốc thành công",
                inventoryService.getAlerts(),
                200
        ));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiDataResponse<List<StockTransactionResponse>>> getTransactions(
            @RequestParam(required = false) Long medicineId
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy lịch sử nhập-xuất-hủy kho thuốc thành công",
                inventoryService.getTransactions(medicineId),
                200
        ));
    }
}
