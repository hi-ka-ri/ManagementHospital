package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.response.GatewayCheckoutResponse;
import ra.demo.model.dto.response.ProvisionedAccountResponse;
import ra.demo.model.dto.response.PublicBookingResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.*;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.InvoiceRepository;
import ra.demo.repository.UserRepository;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final InvoiceRepository invoiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final PatientAccountProvisioningService provisioningService;
    private final PublicBookingService publicBookingService;
    private final PaymentGatewayService paymentGatewayService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Value("${app.payment.webhook-secret:medcare-demo-webhook-secret}")
    private String webhookSecret = "medcare-demo-webhook-secret";

    @Value("${app.payment.demo-confirm-enabled:true}")
    private boolean demoConfirmEnabled = true;

    @Value("${app.vietqr.bank-id:MB}")
    private String vietQrBankId = "MB";

    @Value("${app.vietqr.account-no:0901234567}")
    private String vietQrAccountNo = "0901234567";

    @Value("${app.vietqr.account-name:PHONG KHAM DA KHOA MEDCARE}")
    private String vietQrAccountName = "PHONG KHAM DA KHOA MEDCARE";

    /**
     * Automatically creates or updates an UNPAID MEDICINE invoice after a doctor prescribes medicines.
     */
    @Transactional
    public Invoice createOrUpdateMedicineInvoice(MedicalRecord record) {
        if (record == null || record.getAppointment() == null) {
            return null;
        }
        List<PrescribedMedicine> prescribed = record.getPrescribedMedicines();
        double medicineTotal = 0.0;
        if (prescribed != null) {
            for (PrescribedMedicine pm : prescribed) {
                if (pm.getMedicine() != null) {
                    medicineTotal += pm.getMedicine().getPrice() * pm.getQuantity();
                }
            }
        }

        Optional<Invoice> existingOpt = invoiceRepository.findByAppointmentIdAndInvoiceType(
                record.getAppointment().getId(), InvoiceType.MEDICINE
        );

        if (medicineTotal <= 0) {
            if (existingOpt.isPresent() && existingOpt.get().getStatus() == InvoiceStatus.UNPAID) {
                Invoice existing = existingOpt.get();
                existing.setStatus(InvoiceStatus.CANCELLED);
                invoiceRepository.save(existing);
            }
            return null;
        }

        if (existingOpt.isPresent()) {
            Invoice existing = existingOpt.get();
            if (existing.getStatus() == InvoiceStatus.PAID) {
                return existing;
            }
            String transferContent = "MEDCARE THUOC " + existing.getInvoiceCode();
            existing.setMedicalRecord(record);
            existing.setMedicineFee(medicineTotal);
            existing.setAmount(medicineTotal);
            existing.setStatus(InvoiceStatus.UNPAID);
            existing.setTransferContent(transferContent);
            existing.setQrPayload(buildVietQrUrl(medicineTotal, transferContent));
            return invoiceRepository.save(existing);
        }

        String invoiceCode = generateUniqueMedicineInvoiceCode();
        String transferContent = "MEDCARE THUOC " + invoiceCode;
        Invoice created = invoiceRepository.save(Invoice.builder()
                .invoiceCode(invoiceCode)
                .appointment(record.getAppointment())
                .medicalRecord(record)
                .invoiceType(InvoiceType.MEDICINE)
                .consultationFee(0.0)
                .medicineFee(medicineTotal)
                .amount(medicineTotal)
                .paymentMethod(PaymentMethod.QR_TRANSFER)
                .paymentGateway(PaymentGateway.VIETQR)
                .status(InvoiceStatus.UNPAID)
                .transferContent(transferContent)
                .qrPayload(buildVietQrUrl(medicineTotal, transferContent))
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.log(
                "CREATE_MEDICINE_INVOICE",
                record.getDoctor() != null ? record.getDoctor().getUsername() : "system",
                "Invoice",
                created.getId(),
                "Tự động tạo hóa đơn tiền thuốc " + invoiceCode + " (" + Math.round(medicineTotal) + " VNĐ)"
        );
        return created;
    }

    /**
     * Flow A: Confirm Online QR Transfer payment (via valid webhook secret or demo test endpoint).
     * Works for both CONSULTATION invoices (provisions patient account) and MEDICINE invoices.
     */
    @Transactional
    public PublicBookingResponse confirmOnlineQrPayment(String invoiceCode, String providedSecret, boolean demoMode) {
        if (demoMode) {
            if (!demoConfirmEnabled) {
                throw new ForbiddenException("Chức năng giả lập thanh toán đã bị tắt trên môi trường này");
            }
        } else {
            if (providedSecret == null || !providedSecret.equals(webhookSecret)) {
                throw new ForbiddenException("Chữ ký webhook thanh toán không hợp lệ");
            }
        }

        Invoice invoice = invoiceRepository.findByInvoiceCode(invoiceCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn: " + invoiceCode));

        if (invoice.getInvoiceType() == InvoiceType.CONSULTATION && invoice.getPaymentMethod() != PaymentMethod.QR_TRANSFER) {
            throw new ApiException("Hóa đơn này thuộc phương thức thanh toán tiền mặt tại quầy, không thể xác nhận qua QR Online");
        }

        return finalizeOnlinePayment(invoice, PaymentGateway.VIETQR, null, demoMode ? "demo-webhook" : "payment-webhook");
    }

    /**
     * Creates a signed VNPay Sandbox checkout URL (HMAC-SHA512).
     */
    @Transactional(readOnly = true)
    public GatewayCheckoutResponse createVnPaySandboxCheckout(String invoiceCode, String clientIp) {
        Invoice invoice = requirePayableInvoice(invoiceCode);
        return paymentGatewayService.buildVnPaySandboxCheckout(invoice, clientIp);
    }

    /**
     * Verifies VNPay IPN HMAC-SHA512 signature & exact amount and marks the invoice PAID.
     */
    @Transactional
    public PublicBookingResponse confirmVnPayIpn(Map<String, String> params) {
        String invoiceCode = paymentGatewayService.verifyVnPayIpnAndExtractInvoiceCode(params);
        Invoice invoice = invoiceRepository.findByInvoiceCode(invoiceCode)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn: " + invoiceCode));

        String rawVnpAmount = params.get("vnp_Amount");
        long expectedVnpAmount = Math.round(invoice.getAmount() * 100);
        if (rawVnpAmount == null || !rawVnpAmount.trim().equals(String.valueOf(expectedVnpAmount))) {
            throw new ApiException("Số tiền thanh toán VNPay không khớp với giá trị hóa đơn");
        }

        String txnNo = params.get("vnp_TransactionNo");
        return finalizeOnlinePayment(invoice, PaymentGateway.VNPAY, txnNo, "vnpay-ipn");
    }

    /**
     * Creates a signed MoMo Sandbox checkout payload (HMAC-SHA256).
     */
    @Transactional(readOnly = true)
    public GatewayCheckoutResponse createMoMoSandboxCheckout(String invoiceCode) {
        Invoice invoice = requirePayableInvoice(invoiceCode);
        return paymentGatewayService.buildMoMoSandboxCheckout(invoice);
    }

    /**
     * Verifies MoMo IPN HMAC-SHA256 signature & exact amount and marks the invoice PAID.
     */
    @Transactional
    public PublicBookingResponse confirmMoMoIpn(Map<String, String> payload) {
        String invoiceCode = paymentGatewayService.verifyMoMoIpnAndExtractInvoiceCode(payload);
        Invoice invoice = invoiceRepository.findByInvoiceCode(invoiceCode)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn: " + invoiceCode));

        String rawAmount = payload.get("amount");
        long expectedAmount = Math.round(invoice.getAmount());
        if (rawAmount == null || !rawAmount.trim().equals(String.valueOf(expectedAmount))) {
            throw new ApiException("Số tiền thanh toán MoMo không khớp với giá trị hóa đơn");
        }

        String transId = payload.get("transId");
        return finalizeOnlinePayment(invoice, PaymentGateway.MOMO, transId, "momo-ipn");
    }

    private Invoice requirePayableInvoice(String invoiceCode) {
        Invoice invoice = invoiceRepository.findByInvoiceCode(invoiceCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn: " + invoiceCode));
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException("Hóa đơn này đã được thanh toán");
        }
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new ApiException("Hóa đơn đã bị hủy, không thể thanh toán");
        }
        return invoice;
    }

    private PublicBookingResponse finalizeOnlinePayment(Invoice invoice, PaymentGateway gateway, String gatewayTxnRef, String actor) {
        Appointment appointment = invoice.getAppointment();

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            ProvisionedAccountResponse existing = invoice.getInvoiceType() == InvoiceType.CONSULTATION
                    ? provisioningService.provisionForPaidAppointment(appointment, invoice)
                    : null;
            return publicBookingService.toBookingResponse(appointment, invoice, existing);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED
                || (invoice.getInvoiceType() == InvoiceType.CONSULTATION
                && (appointment.getStatus() == AppointmentStatus.EXPIRED_CANCELLED
                || appointment.getStatus() == AppointmentStatus.CANCELLED))) {
            throw new ApiException("Hóa đơn đã bị hủy hoặc quá hạn thanh toán 15 phút. Vui lòng đặt lịch mới.");
        }

        if (invoice.getInvoiceType() == InvoiceType.CONSULTATION
                && appointment.getPaymentExpiresAt() != null
                && appointment.getPaymentExpiresAt().isBefore(LocalDateTime.now())) {
            appointment.setStatus(AppointmentStatus.EXPIRED_CANCELLED);
            invoice.setStatus(InvoiceStatus.CANCELLED);
            appointmentRepository.save(appointment);
            invoiceRepository.save(invoice);
            throw new ApiException("Hóa đơn đã quá thời hạn giữ chỗ 15 phút và bị hủy tự động. Vui lòng đặt lịch mới.");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaymentMethod(PaymentMethod.QR_TRANSFER);
        invoice.setPaymentGateway(gateway);
        if (gatewayTxnRef != null && !gatewayTxnRef.isBlank()) {
            invoice.setGatewayTxnRef(gatewayTxnRef);
        }
        invoice.setPaidAt(LocalDateTime.now());
        invoiceRepository.save(invoice);

        ProvisionedAccountResponse account = null;
        if (invoice.getInvoiceType() == InvoiceType.CONSULTATION) {
            appointment.setStatus(AppointmentStatus.CONFIRMED);
            appointmentRepository.save(appointment);
            account = provisioningService.provisionForPaidAppointment(appointment, invoice);
            if (notificationService != null) {
                notificationService.notifyAppointmentStatusChange(appointment);
                if (appointment.getDoctor() != null) {
                    notificationService.notifyUser(
                            appointment.getDoctor(),
                            NotificationType.APPOINTMENT_CONFIRMED,
                            "Có bệnh nhân mới đã thanh toán lịch khám",
                            "Bệnh nhân " + (appointment.getGuestFullName() != null ? appointment.getGuestFullName() : "")
                                    + " đã xác nhận thanh toán (" + invoice.getInvoiceCode() + ").",
                            "/doctor/exams"
                    );
                }
            }
        }

        auditLogService.log(
                "CONFIRM_ONLINE_PAYMENT_" + gateway.name(),
                actor,
                "Invoice",
                invoice.getId(),
                "Xác nhận thanh toán " + gateway.name() + " cho hóa đơn " + invoice.getInvoiceCode()
                        + " (" + invoice.getInvoiceType() + ")"
        );
        log.info("Confirmed online payment gateway={} invoiceCode={} type={}",
                gateway, invoice.getInvoiceCode(), invoice.getInvoiceType());

        return publicBookingService.toBookingResponse(appointment, invoice, account);
    }

    /**
     * Flow B: Receptionist / Admin confirms Counter Cash payment (supports both CONSULTATION and MEDICINE invoices).
     */
    @Transactional
    public PublicBookingResponse confirmCounterCashPayment(String bookingOrInvoiceCode, String cashierUsername) {
        User cashier = userRepository.findByUsername(cashierUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản thu ngân"));

        String trimmed = bookingOrInvoiceCode == null ? "" : bookingOrInvoiceCode.trim();
        Invoice invoice = invoiceRepository.findByInvoiceCode(trimmed)
                .or(() -> invoiceRepository.findByAppointmentBookingCodeAndInvoiceType(trimmed, InvoiceType.CONSULTATION))
                .or(() -> invoiceRepository.findFirstByAppointmentBookingCodeOrderByCreatedAtAsc(trimmed))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu hẹn hoặc hóa đơn: " + trimmed));

        Appointment appointment = invoice.getAppointment();

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            ProvisionedAccountResponse existing = invoice.getInvoiceType() == InvoiceType.CONSULTATION
                    ? provisioningService.provisionForPaidAppointment(appointment, invoice)
                    : null;
            return publicBookingService.toBookingResponse(appointment, invoice, existing);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED
                || (invoice.getInvoiceType() == InvoiceType.CONSULTATION
                && (appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.EXPIRED_CANCELLED))) {
            throw new ApiException("Phiếu đặt lịch hoặc hóa đơn này đã bị hủy, không thể xác nhận thu tiền");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaymentMethod(PaymentMethod.CASH);
        invoice.setPaymentGateway(PaymentGateway.CASH);
        invoice.setConfirmedBy(cashier);
        invoice.setPaidAt(LocalDateTime.now());
        invoiceRepository.save(invoice);

        ProvisionedAccountResponse account = null;
        if (invoice.getInvoiceType() == InvoiceType.CONSULTATION) {
            appointment.setStatus(AppointmentStatus.CONFIRMED);
            appointmentRepository.save(appointment);
            account = provisioningService.provisionForPaidAppointment(appointment, invoice);
            if (notificationService != null) {
                notificationService.notifyAppointmentStatusChange(appointment);
                if (appointment.getDoctor() != null) {
                    notificationService.notifyUser(
                            appointment.getDoctor(),
                            NotificationType.APPOINTMENT_CONFIRMED,
                            "Bệnh nhân đã thanh toán tiền mặt tại quầy",
                            "Bệnh nhân " + (appointment.getGuestFullName() != null ? appointment.getGuestFullName() : "")
                                    + " sẵn sàng vào phòng khám (" + appointment.getBookingCode() + ").",
                            "/doctor/exams"
                    );
                }
            }
        }

        auditLogService.log(
                "CONFIRM_COUNTER_CASH_PAYMENT",
                cashier.getUsername(),
                "Invoice",
                invoice.getId(),
                "Thu ngân xác nhận thu tiền mặt cho hóa đơn " + invoice.getInvoiceCode()
                        + " (" + invoice.getInvoiceType() + ")"
        );
        log.info("Confirmed COUNTER CASH payment for invoiceCode={} type={} by cashier={}",
                invoice.getInvoiceCode(), invoice.getInvoiceType(), cashier.getUsername());

        return publicBookingService.toBookingResponse(appointment, invoice, account);
    }

    @Transactional(readOnly = true)
    public List<PublicBookingResponse> searchCounterBookings(String query, InvoiceStatus status) {
        return invoiceRepository.searchInvoices(query, status).stream()
                .map(inv -> publicBookingService.toBookingResponse(inv.getAppointment(), inv, null))
                .collect(Collectors.toList());
    }

    private String buildVietQrUrl(double amount, String transferContent) {
        long roundedAmount = Math.round(amount);
        String encodedInfo = URLEncoder.encode(transferContent, StandardCharsets.UTF_8);
        String encodedName = URLEncoder.encode(vietQrAccountName, StandardCharsets.UTF_8);
        return String.format("https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                vietQrBankId, vietQrAccountNo, roundedAmount, encodedInfo, encodedName);
    }

    private String generateUniqueMedicineInvoiceCode() {
        String datePart = LocalDateTime.now().format(CODE_DATE_FMT);
        for (int i = 0; i < 20; i++) {
            StringBuilder sb = new StringBuilder(5);
            for (int j = 0; j < 5; j++) {
                sb.append(CODE_CHARS.charAt(SECURE_RANDOM.nextInt(CODE_CHARS.length())));
            }
            String code = "INV-MED-" + datePart + "-" + sb;
            if (invoiceRepository.findByInvoiceCode(code).isEmpty()) {
                return code;
            }
        }
        return "INV-MED-" + datePart + "-" + (System.currentTimeMillis() % 100000);
    }
}
