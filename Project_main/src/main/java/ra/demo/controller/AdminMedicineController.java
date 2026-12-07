package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.entity.Medicine;
import ra.demo.service.MedicineService;

@RestController
@RequestMapping("/api/v1/admin/medicines")
@RequiredArgsConstructor
public class AdminMedicineController {
    private final MedicineService service;

    @GetMapping
    public ResponseEntity<ApiDataResponse<Page<Medicine>>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("name").ascending());
        Page<Medicine> result = service.getAll(search, pageable);
        return ResponseEntity.ok(ApiDataResponse.success("Lấy danh mục thuốc thành công", result, 200));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiDataResponse<Medicine>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy thông tin thuốc thành công", service.getById(id), 200));
    }

    @PostMapping
    public ResponseEntity<ApiDataResponse<Medicine>> create(@Valid @RequestBody Medicine medicine) {
        Medicine result = service.create(medicine);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiDataResponse.success("Thêm thuốc mới vào kho thành công", result, 201));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiDataResponse<Medicine>> update(@PathVariable Long id, @Valid @RequestBody Medicine medicine) {
        Medicine result = service.update(id, medicine);
        return ResponseEntity.ok(ApiDataResponse.success("Cập nhật thông tin thuốc thành công", result, 200));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiDataResponse<Void>> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiDataResponse.success("Xóa thuốc khỏi danh mục thành công", null, 200));
    }
}
