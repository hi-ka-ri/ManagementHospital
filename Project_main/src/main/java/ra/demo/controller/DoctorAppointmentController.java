package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ra.demo.model.dto.request.AppointmentStatusRequest;
import ra.demo.model.dto.request.MedicalRecordRequest;
import ra.demo.model.dto.request.MedicalRecordUpdateRequest;
import ra.demo.model.dto.request.ProfileUpdateRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.DoctorDashboardResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.service.AppointmentService;
import ra.demo.service.MedicalRecordService;
import ra.demo.service.UserService;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/doctor")
@RequiredArgsConstructor
public class DoctorAppointmentController {
    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;
    private final UserService userService;

    // ─────────────────── DASHBOARD ───────────────────

    /** Tổng quan: tổng lịch, hôm nay, đang chờ, hoàn thành, tổng bệnh án */
    @GetMapping("/dashboard")
    public ResponseEntity<ApiDataResponse<DoctorDashboardResponse>> dashboard(Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get doctor dashboard successfully",
                appointmentService.getDoctorDashboard(a.getName()), 200));
    }

    // ─────────────────── APPOINTMENTS ───────────────────

    /** Toàn bộ lịch khám của bác sĩ (có phân trang) */
    @GetMapping("/appointments")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> list(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get doctor appointments successfully",
                appointmentService.doctorAppointments(a.getName(),
                        PageRequest.of(page, size, Sort.by("appointmentTime").descending())), 200));
    }

    /** Lịch khám trong ngày hôm nay */
    @GetMapping("/appointments/today")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> today(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get today appointments successfully",
                appointmentService.doctorAppointmentsToday(a.getName(),
                        PageRequest.of(page, size, Sort.by("appointmentTime").ascending())), 200));
    }

    /**
     * Lọc lịch khám theo: trạng thái, khoảng ngày
     * Tất cả param đều optional
     */
    @GetMapping("/appointments/filter")
    public ResponseEntity<ApiDataResponse<Page<AppointmentResponse>>> filter(Authentication a,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Filter appointments successfully",
                appointmentService.doctorFilterAppointments(a.getName(), status, from, to,
                        PageRequest.of(page, size, Sort.by("appointmentTime").descending())), 200));
    }

    /** Cập nhật trạng thái lịch khám */
    @PutMapping("/appointments/{id}/status")
    public ResponseEntity<ApiDataResponse<AppointmentResponse>> status(
            @PathVariable Long id, @Valid @RequestBody AppointmentStatusRequest r, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Update appointment status successfully",
                appointmentService.updateStatusByDoctor(id, r, a.getName()), 200));
    }

    // ─────────────────── MEDICAL RECORDS ───────────────────

    /** Upload bệnh án mới kèm file */
    @PostMapping(value = "/records/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> upload(
            @Valid @ModelAttribute MedicalRecordRequest r,
            @RequestPart("file") MultipartFile file,
            Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Upload medical record successfully",
                medicalRecordService.upload(r, file, a.getName()), 200));
    }

    /** Danh sách bệnh án do bác sĩ tạo */
    @GetMapping("/records")
    public ResponseEntity<ApiDataResponse<Page<MedicalRecordResponse>>> records(Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get doctor records successfully",
                medicalRecordService.doctorRecords(a.getName(),
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Chi tiết một bệnh án */
    @GetMapping("/records/{id}")
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> recordById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiDataResponse.success("Get medical record successfully",
                medicalRecordService.findById(id), 200));
    }

    /** Sửa chẩn đoán trong bệnh án (chỉ bác sĩ tạo ra) */
    @PutMapping("/records/{id}")
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> updateRecord(
            @PathVariable Long id,
            @Valid @RequestBody MedicalRecordUpdateRequest r,
            Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Update medical record successfully",
                medicalRecordService.updateRecord(id, r, a.getName()), 200));
    }

    /** Toàn bộ bệnh án của một bệnh nhân do bác sĩ này tạo */
    @GetMapping("/records/patient/{patientId}")
    public ResponseEntity<ApiDataResponse<List<MedicalRecordResponse>>> recordsByPatient(
            @PathVariable Long patientId, Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get records by patient successfully",
                medicalRecordService.findByPatientForDoctor(patientId, a.getName()), 200));
    }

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

    // ─────────────────── PATIENTS ───────────────────

    /** Danh sách bệnh nhân từng khám với bác sĩ này */
    @GetMapping("/patients")
    public ResponseEntity<ApiDataResponse<List<UserResponse>>> myPatients(Authentication a) {
        return ResponseEntity.ok(ApiDataResponse.success("Get my patients successfully",
                appointmentService.getMyPatients(a.getName()), 200));
    }
}
