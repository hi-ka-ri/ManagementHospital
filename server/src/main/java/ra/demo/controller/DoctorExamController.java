package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.DoctorExamRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.service.DoctorExamService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/doctor/exams")
@RequiredArgsConstructor
public class DoctorExamController {

    private final DoctorExamService doctorExamService;

    @GetMapping("/appointments")
    public ResponseEntity<ApiDataResponse<List<AppointmentResponse>>> getExamAppointments(Authentication authentication) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách lịch khám đã xác nhận thành công",
                doctorExamService.getExamAppointments(authentication.getName()),
                200
        ));
    }

    @PostMapping("/appointments/{appointmentId}/complete")
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> completeExamination(
            @PathVariable Long appointmentId,
            @Valid @RequestBody DoctorExamRequest request,
            Authentication authentication
    ) {
        MedicalRecordResponse saved = doctorExamService.saveExaminationResult(
                appointmentId, request, authentication.getName()
        );
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lưu kết quả khám, sinh hiệu và nhận xét bác sĩ thành công",
                saved,
                200
        ));
    }
}
