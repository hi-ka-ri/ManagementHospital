package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ra.demo.model.dto.request.DoctorExamRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.DoctorExamContextResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.service.DoctorExamService;
import ra.demo.service.PdfPrescriptionService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/doctor/exams")
@RequiredArgsConstructor
public class DoctorExamController {

    private final DoctorExamService doctorExamService;
    private final PdfPrescriptionService pdfPrescriptionService;

    @GetMapping("/appointments")
    public ResponseEntity<ApiDataResponse<List<AppointmentResponse>>> getExamAppointments(Authentication authentication) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách lịch khám đã xác nhận thành công",
                doctorExamService.getExamAppointments(authentication.getName()),
                200
        ));
    }

    @GetMapping("/appointments/{appointmentId}/context")
    public ResponseEntity<ApiDataResponse<DoctorExamContextResponse>> getExamContext(
            @PathVariable Long appointmentId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy hồ sơ bệnh nhân & dòng thời gian khám thành công",
                doctorExamService.getExaminationContext(appointmentId, authentication.getName()),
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
                "Lưu kết quả khám, sinh hiệu, xét nghiệm và nhận xét bác sĩ thành công",
                saved,
                200
        ));
    }

    @PostMapping(value = "/upload-attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiDataResponse<Map<String, String>>> uploadLabAttachment(
            @RequestPart("file") MultipartFile file
    ) {
        String url = doctorExamService.uploadLabAttachment(file);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tải tệp kết quả xét nghiệm thành công",
                Map.of("fileUrl", url),
                200
        ));
    }

    @GetMapping("/records/{recordId}/prescription-pdf")
    public ResponseEntity<byte[]> downloadPrescriptionPdf(@PathVariable Long recordId) {
        byte[] pdf = pdfPrescriptionService.generatePrescriptionPdf(recordId, null);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("DonThuoc-" + recordId + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
