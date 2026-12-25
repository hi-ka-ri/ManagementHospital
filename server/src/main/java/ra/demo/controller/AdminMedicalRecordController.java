package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.service.MedicalRecordService;
import ra.demo.service.PdfPrescriptionService;

@RestController
@RequestMapping("/api/v1/admin/records")
@RequiredArgsConstructor
public class AdminMedicalRecordController {
    private final MedicalRecordService service;
    private final PdfPrescriptionService pdfPrescriptionService;

    @GetMapping
    public ResponseEntity<ApiDataResponse<Page<MedicalRecordResponse>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get medical records successfully",
                service.findAll(PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiDataResponse<MedicalRecordResponse>> detail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiDataResponse.success("Get medical record successfully", service.findById(id), 200));
    }

    // ===== Mới =====

    /** Toàn bộ bệnh án của một bệnh nhân (theo patientId) */
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<ApiDataResponse<Page<MedicalRecordResponse>>> byPatient(
            @PathVariable Long patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get records by patient successfully",
                service.findByPatientId(patientId, PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Toàn bộ bệnh án do một bác sĩ tạo (theo doctorId) */
    @GetMapping("/doctor/{doctorId}")
    public ResponseEntity<ApiDataResponse<Page<MedicalRecordResponse>>> byDoctor(
            @PathVariable Long doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get records by doctor successfully",
                service.findByDoctorId(doctorId, PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Xóa bệnh án */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiDataResponse<Void>> delete(@PathVariable Long id) {
        service.deleteRecord(id);
        return ResponseEntity.ok(ApiDataResponse.success("Xóa bệnh án thành công", null, 200));
    }

    /** Xuất đơn thuốc PDF tích hợp mã QR */
    @GetMapping("/{id}/prescription-pdf")
    public ResponseEntity<byte[]> downloadPrescriptionPdf(@PathVariable Long id) {
        byte[] pdf = pdfPrescriptionService.generatePrescriptionPdf(id, null);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("DonThuoc-" + id + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
