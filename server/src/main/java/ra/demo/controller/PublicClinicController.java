package ra.demo.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.PublicAiTriageRequest;
import ra.demo.model.dto.request.PublicBookingRequest;
import ra.demo.model.dto.response.*;
import ra.demo.service.PaymentService;
import ra.demo.service.PdfInvoiceService;
import ra.demo.service.PdfPrescriptionService;
import ra.demo.service.PublicAiTriageService;
import ra.demo.service.PublicBookingService;
import ra.demo.service.PublicClinicService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicClinicController {

    private final PublicClinicService publicClinicService;
    private final PublicAiTriageService publicAiTriageService;
    private final PublicBookingService publicBookingService;
    private final PaymentService paymentService;
    private final PdfInvoiceService pdfInvoiceService;
    private final PdfPrescriptionService pdfPrescriptionService;

    @GetMapping("/clinic-info")
    public ResponseEntity<ApiDataResponse<ClinicInfoResponse>> getClinicInfo() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy thông tin phòng khám thành công",
                publicClinicService.getClinicInfo(),
                200
        ));
    }

    @GetMapping("/specialties")
    public ResponseEntity<ApiDataResponse<List<SpecialtyResponse>>> getSpecialties() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh mục chuyên khoa thành công",
                publicClinicService.getActiveSpecialties(),
                200
        ));
    }

    @GetMapping("/doctors")
    public ResponseEntity<ApiDataResponse<List<PublicDoctorResponse>>> getDoctors(
            @RequestParam(required = false) Long specialtyId
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách bác sĩ thành công",
                publicClinicService.getPublicDoctors(specialtyId),
                200
        ));
    }

    @GetMapping("/doctors/{doctorId}/available-slots")
    public ResponseEntity<ApiDataResponse<List<AvailableSlotResponse>>> getAvailableSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy khung giờ khám khả dụng thành công",
                publicClinicService.getAvailableSlots(doctorId, date),
                200
        ));
    }

    @PostMapping("/ai/triage")
    public ResponseEntity<ApiDataResponse<PublicAiTriageResponse>> aiTriage(
            @Valid @RequestBody PublicAiTriageRequest request,
            HttpServletRequest httpRequest
    ) {
        String clientIp = resolveClientIp(httpRequest);
        PublicAiTriageResponse result = publicAiTriageService.triage(request.getSymptoms(), clientIp);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tư vấn phân luồng chuyên khoa thành công",
                result,
                200
        ));
    }

    @PostMapping("/bookings")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> createBooking(
            @Valid @RequestBody PublicBookingRequest request
    ) {
        PublicBookingResponse booking = publicBookingService.createPublicBooking(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiDataResponse.success("Đăng ký lịch khám và xuất hóa đơn thành công", booking, 201));
    }

    @GetMapping("/bookings/{code}")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> getBooking(@PathVariable String code) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tra cứu thông tin đặt lịch thành công",
                publicBookingService.getBookingByCode(code),
                200
        ));
    }

    /** Webhook xác nhận thanh toán QR Online (kiểm tra X-Webhook-Secret) */
    @PostMapping("/payments/qr/webhook")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> qrPaymentWebhook(
            @RequestHeader(value = "X-Webhook-Secret", required = false) String webhookSecret,
            @RequestBody Map<String, String> payload
    ) {
        String invoiceCode = payload.get("invoiceCode");
        PublicBookingResponse result = paymentService.confirmOnlineQrPayment(invoiceCode, webhookSecret, false);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Xác nhận thanh toán QR Online và cấp tài khoản bệnh nhân thành công",
                result,
                200
        ));
    }

    /** Nút giả lập thanh toán QR thành công trên giao diện Demo */
    @PostMapping("/payments/qr/{invoiceCode}/confirm-demo")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> confirmDemoQrPayment(
            @PathVariable String invoiceCode
    ) {
        PublicBookingResponse result = paymentService.confirmOnlineQrPayment(invoiceCode, null, true);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Giả lập thanh toán QR thành công! Tài khoản bệnh nhân đã được khởi tạo.",
                result,
                200
        ));
    }

    /** Tạo liên kết VNPay Sandbox ký HMAC-SHA512 */
    @PostMapping("/payments/vnpay/create/{invoiceCode}")
    public ResponseEntity<ApiDataResponse<GatewayCheckoutResponse>> createVnPayCheckout(
            @PathVariable String invoiceCode,
            HttpServletRequest httpRequest
    ) {
        GatewayCheckoutResponse checkout = paymentService.createVnPaySandboxCheckout(invoiceCode, resolveClientIp(httpRequest));
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tạo phiên thanh toán VNPay Sandbox (HMAC-SHA512) thành công",
                checkout,
                200
        ));
    }

    /** Webhook / IPN VNPay (POST JSON & GET query params chuẩn VNPay) xác thực chữ ký HMAC-SHA512 */
    @PostMapping("/payments/vnpay/ipn")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> vnpayIpnPost(
            @RequestBody Map<String, String> params
    ) {
        PublicBookingResponse result = paymentService.confirmVnPayIpn(params);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Xác thực chữ ký VNPay IPN và thanh toán thành công",
                result,
                200
        ));
    }

    @GetMapping("/payments/vnpay/ipn")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> vnpayIpnGet(
            @RequestParam Map<String, String> params
    ) {
        PublicBookingResponse result = paymentService.confirmVnPayIpn(params);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Xác thực chữ ký VNPay IPN và thanh toán thành công",
                result,
                200
        ));
    }

    /** Tạo phiên thanh toán MoMo Sandbox ký HMAC-SHA256 */
    @PostMapping("/payments/momo/create/{invoiceCode}")
    public ResponseEntity<ApiDataResponse<GatewayCheckoutResponse>> createMoMoCheckout(
            @PathVariable String invoiceCode
    ) {
        GatewayCheckoutResponse checkout = paymentService.createMoMoSandboxCheckout(invoiceCode);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Tạo phiên thanh toán MoMo Sandbox (HMAC-SHA256) thành công",
                checkout,
                200
        ));
    }

    /** Webhook / IPN MoMo xác thực chữ ký HMAC-SHA256 và cập nhật PAID */
    @PostMapping("/payments/momo/ipn")
    public ResponseEntity<ApiDataResponse<PublicBookingResponse>> momoIpn(
            @RequestBody Map<String, String> payload
    ) {
        PublicBookingResponse result = paymentService.confirmMoMoIpn(payload);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Xác thực chữ ký MoMo IPN và thanh toán thành công",
                result,
                200
        ));
    }

    /** Xuất hóa đơn PDF chuẩn font tiếng Việt */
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

    /** Xuất hóa đơn tổng hợp PDF (Phí khám + Tiền thuốc) cho một lịch khám */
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

    /** Xác thực công khai mã đơn thuốc điện tử từ QR (ẩn thông tin nhạy cảm) */
    @GetMapping("/prescriptions/verify/{prescriptionCode}")
    public ResponseEntity<ApiDataResponse<PrescriptionVerificationResponse>> verifyPrescription(
            @PathVariable String prescriptionCode
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Đơn thuốc điện tử hợp lệ",
                pdfPrescriptionService.verifyPrescriptionCode(prescriptionCode),
                200
        ));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
