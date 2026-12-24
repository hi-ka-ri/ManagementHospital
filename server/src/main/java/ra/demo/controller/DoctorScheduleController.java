package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.DoctorLeaveRequest;
import ra.demo.model.dto.request.DoctorScheduleRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.DoctorLeaveResponse;
import ra.demo.model.dto.response.DoctorScheduleResponse;
import ra.demo.service.DoctorScheduleService;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class DoctorScheduleController {

    private final DoctorScheduleService doctorScheduleService;

    // ===== DOCTOR SELF-MANAGEMENT =====

    @GetMapping("/api/v1/doctor/schedule")
    public ResponseEntity<ApiDataResponse<List<DoctorScheduleResponse>>> getMySchedules(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy lịch làm việc của bác sĩ thành công",
                doctorScheduleService.getSchedulesByDoctorUsername(auth.getName()),
                200
        ));
    }

    @PutMapping("/api/v1/doctor/schedule")
    public ResponseEntity<ApiDataResponse<List<DoctorScheduleResponse>>> saveMySchedules(
            @Valid @RequestBody List<DoctorScheduleRequest> requests,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Cập nhật ca làm việc thành công",
                doctorScheduleService.replaceSchedulesForDoctorUsername(auth.getName(), requests),
                200
        ));
    }

    @GetMapping("/api/v1/doctor/leaves")
    public ResponseEntity<ApiDataResponse<List<DoctorLeaveResponse>>> getMyLeaves(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách ngày nghỉ thành công",
                doctorScheduleService.getLeavesByDoctorUsername(auth.getName()),
                200
        ));
    }

    @PostMapping("/api/v1/doctor/leaves")
    public ResponseEntity<ApiDataResponse<DoctorLeaveResponse>> addMyLeave(
            @Valid @RequestBody DoctorLeaveRequest request,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Đăng ký ngày nghỉ thành công",
                doctorScheduleService.addLeaveForDoctorUsername(auth.getName(), request),
                201
        ));
    }

    @DeleteMapping("/api/v1/doctor/leaves/{leaveId}")
    public ResponseEntity<ApiDataResponse<Void>> deleteMyLeave(
            @PathVariable Long leaveId,
            Authentication auth
    ) {
        doctorScheduleService.deleteLeaveForDoctorUsername(leaveId, auth.getName());
        return ResponseEntity.ok(ApiDataResponse.success("Xóa ngày nghỉ thành công", null, 200));
    }

    // ===== ADMIN MANAGEMENT FOR ANY DOCTOR =====

    @GetMapping("/api/v1/admin/doctors/{doctorId}/schedule")
    public ResponseEntity<ApiDataResponse<List<DoctorScheduleResponse>>> getDoctorSchedules(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy lịch làm việc của bác sĩ thành công",
                doctorScheduleService.getSchedulesByDoctorId(doctorId),
                200
        ));
    }

    @PutMapping("/api/v1/admin/doctors/{doctorId}/schedule")
    public ResponseEntity<ApiDataResponse<List<DoctorScheduleResponse>>> saveDoctorSchedules(
            @PathVariable Long doctorId,
            @Valid @RequestBody List<DoctorScheduleRequest> requests,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Cập nhật ca làm việc bác sĩ thành công",
                doctorScheduleService.replaceSchedules(doctorId, requests, auth.getName()),
                200
        ));
    }

    @GetMapping("/api/v1/admin/doctors/{doctorId}/leaves")
    public ResponseEntity<ApiDataResponse<List<DoctorLeaveResponse>>> getDoctorLeaves(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách ngày nghỉ của bác sĩ thành công",
                doctorScheduleService.getLeavesByDoctorId(doctorId),
                200
        ));
    }

    @PostMapping("/api/v1/admin/doctors/{doctorId}/leaves")
    public ResponseEntity<ApiDataResponse<DoctorLeaveResponse>> addDoctorLeave(
            @PathVariable Long doctorId,
            @Valid @RequestBody DoctorLeaveRequest request,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success(
                "Thêm ngày nghỉ cho bác sĩ thành công",
                doctorScheduleService.addLeave(doctorId, request, auth.getName()),
                201
        ));
    }

    @DeleteMapping("/api/v1/admin/doctors/{doctorId}/leaves/{leaveId}")
    public ResponseEntity<ApiDataResponse<Void>> deleteDoctorLeave(
            @PathVariable Long doctorId,
            @PathVariable Long leaveId,
            Authentication auth
    ) {
        doctorScheduleService.deleteLeave(leaveId, doctorId, auth.getName());
        return ResponseEntity.ok(ApiDataResponse.success("Xóa ngày nghỉ của bác sĩ thành công", null, 200));
    }
}
