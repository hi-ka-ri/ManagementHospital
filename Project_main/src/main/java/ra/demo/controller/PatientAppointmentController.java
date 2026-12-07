package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.AppointmentRequest;
import ra.demo.model.dto.request.ProfileUpdateRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.UserRepository;
import ra.demo.service.AppointmentService;
import ra.demo.service.MedicalRecordService;
import ra.demo.service.UserService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/patient")
@RequiredArgsConstructor
public class PatientAppointmentController {
    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;
    private final UserRepository userRepository;
    private final UserService userService;

    // ─────────────────── PROFILE ───────────────────

    /** Xem hồ sơ cá nhân */
    @GetMapping("/profile")
    public ResponseEntity<ApiDataResponse<UserResponse>> getProfile(Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get profile successfully",
                userService.getProfile(a.getName()), 200));
    }

    /** Cập nhật hồ sơ cá nhân (fullName, phone) */
    @PutMapping("/profile")
    public ResponseEntity<ApiDataResponse<UserResponse>> updateProfile(
            @Valid @RequestBody ProfileUpdateRequest r, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Update profile successfully",
                userService.updateProfile(a.getName(), r), 200));
    }

    // ─────────────────── APPOINTMENTS ───────────────────

    /** Đặt lịch khám mới */
    @PostMapping("/appointments")
    public ResponseEntity<ApiDataResponse<AppointmentResponse>> create(
            @Valid @RequestBody AppointmentRequest r, Authentication a) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiDataResponse.success("Create appointment successfully",
                appointmentService.create(r, a.getName()), 201));
    }

    /** Lịch sử toàn bộ lịch khám */
    @GetMapping("/appointments")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> history(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get appointment history successfully",
                appointmentService.patientHistory(a.getName(),
                        PageRequest.of(page, size, Sort.by("appointmentTime").descending())), 200));
    }

    /** Chi tiết một lịch khám (chỉ xem được lịch của chính mình) */
    @GetMapping("/appointments/{id}")
    public ResponseEntity<ApiDataResponse<AppointmentResponse>> detail(
            @PathVariable Long id, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get appointment detail successfully",
                appointmentService.findByIdForPatient(id, a.getName()), 200));
    }

    /** Lịch khám sắp tới (PENDING hoặc APPROVED, thời gian sau hiện tại) */
    @GetMapping("/appointments/upcoming")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> upcoming(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get upcoming appointments successfully",
                appointmentService.patientUpcomingAppointments(a.getName(),
                        PageRequest.of(page, size, Sort.by("appointmentTime").ascending())), 200));
    }

    /** Hủy lịch khám (chỉ khi PENDING hoặc APPROVED) */
    @PutMapping("/appointments/{id}/cancel")
    public ResponseEntity<ApiDataResponse<AppointmentResponse>> cancel(
            @PathVariable Long id, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Cancel appointment successfully",
                appointmentService.cancelByPatient(id, a.getName()), 200));
    }

    // ─────────────────── MEDICAL RECORDS ───────────────────

    /** Danh sách bệnh án của bản thân */
    @GetMapping("/records")
    public ResponseEntity<ApiDataResponse<Page<MedicalRecordResponse>>> records(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get medical record history successfully",
                medicalRecordService.patientRecords(a.getName(),
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Chi tiết một bệnh án (chỉ xem được bệnh án của chính mình) */
    @GetMapping("/records/{id}")
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> recordDetail(
            @PathVariable Long id, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get medical record detail successfully",
                medicalRecordService.findByIdForPatient(id, a.getName()), 200));
    }

    // ─────────────────── DOCTORS ───────────────────

    /** Danh sách bác sĩ đang hoạt động */
    @GetMapping("/doctors")
    public ResponseEntity<ApiDataResponse<List<UserResponse>>> doctors() {
        List<UserResponse> doctors = userRepository
                .findByRoleAndActiveTrue(RoleName.DOCTOR, PageRequest.of(0, 100))
                .getContent()
                .stream()
                .map(ResponseMapper::toUser)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiDataResponse.success("Get doctors successfully", doctors, 200));
    }

    /** Tìm kiếm bác sĩ theo tên (không phân biệt hoa thường) */
    @GetMapping("/doctors/search")
    public ResponseEntity<ApiDataResponse<List<UserResponse>>> searchDoctors(
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        List<UserResponse> doctors = userRepository
                .findByRoleAndFullNameContainingIgnoreCaseAndActiveTrue(
                        RoleName.DOCTOR, name,
                        PageRequest.of(page, size, Sort.by("fullName").ascending()))
                .getContent()
                .stream()
                .map(ResponseMapper::toUser)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiDataResponse.success("Search doctors successfully", doctors, 200));
    }
}
