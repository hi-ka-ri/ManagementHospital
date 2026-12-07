package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.entity.Medicine;
import ra.demo.service.MedicineService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/doctor/medicines")
@RequiredArgsConstructor
public class DoctorMedicineController {
    private final MedicineService service;

    @GetMapping
    public ResponseEntity<ApiDataResponse<List<Medicine>>> listAll() {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy danh sách thuốc kê đơn thành công", service.listAll(), 200));
    }
}
