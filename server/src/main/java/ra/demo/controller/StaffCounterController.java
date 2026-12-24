package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.PublicBookingResponse;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.service.PaymentService;
import ra.demo.service.PdfInvoiceService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/staff/counter")
@RequiredArgsConstructor
public class StaffCounterController {

    private final PaymentService paymentService;
    private final PdfInvoiceService pdfInvoiceService;

    @GetMapping("/bookings")
    public ResponseEntity<ApiDataResponse<List<PublicBookingResponse>>> searchBookings(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) InvoiceStatus status
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tra cứu danh sách tiếp đón & thu ngân thành công",
                paymentService.searchCounterBookings(query, status),
                200
        ));
    }

    @PostMapping("/bookings/{code}/confirm-cash")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> confirmCashPayment(
            @PathVariable String code,
            Authentication authentication
    ) {
        PublicBookingResponse confirmed = paymentService.confirmCounterCashPayment(code, authentication.getName());
        return ResponseEntity.ok(ApiDataResponse.success(
                "Xác nhận thu tiền mặt tại quầy và cấp tài khoản bệnh nhân thành công",
                confirmed,
                200
        ));
    }

    @GetMapping("/invoices/{invoiceCode}/pdf")
    public ResponseEntity<byte[]> downloadInvoicePdf(@PathVariable String invoiceCode) {
        byte[] pdf = pdfInvoiceService.generateInvoicePdf(invoiceCode, null);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("HoaDon-" + invoiceCode.replaceAll("[^A-Za-z0-9_-]", "") + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/appointments/{appointmentId}/combined-invoice-pdf")
    public ResponseEntity<byte[]> downloadCombinedInvoicePdf(@PathVariable Long appointmentId) {
        byte[] pdf = pdfInvoiceService.generateCombinedAppointmentPdf(appointmentId, null);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("HoaDonTongHop-" + appointmentId + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
