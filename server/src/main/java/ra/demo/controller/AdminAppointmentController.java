package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.AppointmentStatusRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.service.AppointmentService;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/admin/appointments")
@RequiredArgsConstructor
public class AdminAppointmentController {
    private final AppointmentService service;

    @GetMapping
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(
                ApiDataResponse.success("Get appointments successfully",
                        service.findAll(PageRequest.of(page, size, Sort.by("appointmentTime").descending())), 200));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiDataResponse<AppointmentResponse>> status(
            @PathVariable Long id, @Valid @RequestBody AppointmentStatusRequest r) {
        return ResponseEntity.ok(
                ApiDataResponse.success("Update appointment status successfully", service.updateStatus(id, r), 200));
    }

    // ===== Mới =====

    /** Lịch khám trong ngày hôm nay */
    @GetMapping("/today")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> today(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get today appointments successfully",
                service.findToday(PageRequest.of(page, size, Sort.by("appointmentTime").ascending())), 200));
    }

    /**
     * Lọc lịch khám nâng cao: status, doctorId, patientId, from, to
     * Tất cả param đều optional
     */
    @GetMapping("/filter")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> filter(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Filter appointments successfully",
                service.filterAppointments(status, doctorId, patientId, from, to,
                        PageRequest.of(page, size, Sort.by("appointmentTime").descending())), 200));
    }

    /** Xóa lịch khám (admin xử lý trường hợp sai/spam) */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiDataResponse<Void>> delete(@PathVariable Long id) {
        service.deleteAppointment(id);
        return ResponseEntity.ok(ApiDataResponse.success("Xóa lịch khám thành công", null, 200));
    }
}
