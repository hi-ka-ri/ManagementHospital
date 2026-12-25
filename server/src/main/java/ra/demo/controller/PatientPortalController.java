package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.PatientPortalOverviewResponse;
import ra.demo.service.PatientPortalService;
import ra.demo.service.PdfInvoiceService;
import ra.demo.service.PdfPrescriptionService;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/patient/portal")
@RequiredArgsConstructor
public class PatientPortalController {

    private final PatientPortalService patientPortalService;
    private final PdfInvoiceService pdfInvoiceService;
    private final PdfPrescriptionService pdfPrescriptionService;

    @GetMapping("/overview")
    public ResponseEntity<ApiDataResponse<PatientPortalOverviewResponse>> getOverview(Authentication authentication) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy thông tin Cổng Hồ sơ Bệnh nhân thành công",
                patientPortalService.getOverview(authentication.getName()),
                200
        ));
    }

    @PostMapping("/records/{recordId}/explain-prescription")
    public ResponseEntity<ApiDataResponse<Map<String, String>>> explainPrescription(
            @PathVariable Long recordId,
            Authentication authentication
    ) {
        String explanation = patientPortalService.explainPrescription(recordId, authentication.getName());
        return ResponseEntity.ok(ApiDataResponse.success(
                "Giải thích đơn thuốc thành công",
                Map.of("reply", explanation),
                200
        ));
    }

    @GetMapping("/invoices/{invoiceCode}/pdf")
    public ResponseEntity<byte[]> downloadMyInvoicePdf(
            @PathVariable String invoiceCode,
            Authentication authentication
    ) {
        byte[] pdf = pdfInvoiceService.generateInvoicePdf(invoiceCode, authentication.getName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("HoaDon-" + invoiceCode.replaceAll("[^A-Za-z0-9_-]", "") + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/appointments/{appointmentId}/combined-invoice-pdf")
    public ResponseEntity<byte[]> downloadMyCombinedInvoicePdf(
            @PathVariable Long appointmentId,
            Authentication authentication
    ) {
        byte[] pdf = pdfInvoiceService.generateCombinedAppointmentPdf(appointmentId, authentication.getName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("HoaDonTongHop-" + appointmentId + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/records/{recordId}/prescription-pdf")
    public ResponseEntity<byte[]> downloadMyPrescriptionPdf(
            @PathVariable Long recordId,
            Authentication authentication
    ) {
        byte[] pdf = pdfPrescriptionService.generatePrescriptionPdf(recordId, authentication.getName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("DonThuoc-" + recordId + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
