package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.MedicationReminderRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.MedicationReminderResponse;
import ra.demo.service.MedicationReminderService;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MedicationReminderController {

    private final MedicationReminderService reminderService;

    // ===== PATIENT SELF-SERVICE =====

    @GetMapping("/api/v1/patient/reminders")
    public ResponseEntity<ApiDataResponse<List<MedicationReminderResponse>>> getMyReminders(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách lịch nhắc uống thuốc thành công",
                reminderService.getMyReminders(auth.getName()),
                200
        ));
    }

    @PostMapping("/api/v1/patient/reminders")
    public ResponseEntity<ApiDataResponse<MedicationReminderResponse>> createMyReminder(
            @Valid @RequestBody MedicationReminderRequest req,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Tạo lịch nhắc uống thuốc qua email thành công",
                reminderService.createForPatientUsername(auth.getName(), req),
                201
        ));
    }

    @PutMapping("/api/v1/patient/reminders/{id}")
    public ResponseEntity<ApiDataResponse<MedicationReminderResponse>> updateMyReminder(
            @PathVariable Long id,
            @Valid @RequestBody MedicationReminderRequest req,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Cập nhật lịch nhắc uống thuốc thành công",
                reminderService.updateReminder(id, req, auth.getName(), false),
                200
        ));
    }

    @PatchMapping("/api/v1/patient/reminders/{id}/toggle")
    public ResponseEntity<ApiDataResponse<MedicationReminderResponse>> toggleMyReminder(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body,
            Authentication auth
    ) {
        boolean active = Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(ApiDataResponse.success(
                active ? "Đã bật lịch nhắc uống thuốc" : "Đã tạm dừng lịch nhắc uống thuốc",
                reminderService.toggleActive(id, active, auth.getName(), false),
                200
        ));
    }

    @DeleteMapping("/api/v1/patient/reminders/{id}")
    public ResponseEntity<ApiDataResponse<Void>> deleteMyReminder(
            @PathVariable Long id,
            Authentication auth
    ) {
        reminderService.deleteReminder(id, auth.getName(), false);
        return ResponseEntity.ok(ApiDataResponse.success("Đã xóa lịch nhắc uống thuốc", null, 200));
    }

    @PostMapping("/api/v1/patient/reminders/{id}/test-email")
    public ResponseEntity<ApiDataResponse<Void>> sendTestEmailNow(
            @PathVariable Long id,
            Authentication auth
    ) {
        reminderService.sendTestReminderNow(id, auth.getName(), false);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Đã gửi email nhắc uống thuốc thử và đẩy thông báo tức thời thành công",
                null,
                200
        ));
    }

    // ===== DOCTOR / ADMIN MANAGEMENT FOR CHRONIC PATIENTS =====

    @GetMapping("/api/v1/doctor/patients/{patientId}/reminders")
    public ResponseEntity<ApiDataResponse<List<MedicationReminderResponse>>> getPatientReminders(
            @PathVariable Long patientId
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy lịch nhắc uống thuốc của bệnh nhân thành công",
                reminderService.getRemindersByPatientId(patientId),
                200
        ));
    }

    @PostMapping("/api/v1/doctor/patients/{patientId}/reminders")
    public ResponseEntity<ApiDataResponse<MedicationReminderResponse>> createForPatient(
            @PathVariable Long patientId,
            @Valid @RequestBody MedicationReminderRequest req,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Đã thiết lập lịch nhắc uống thuốc tự động cho bệnh nhân",
                reminderService.createForPatientId(patientId, req, auth.getName()),
                201
        ));
    }
}
