package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.response.ProvisionedAccountResponse;
import ra.demo.model.dto.response.PublicBookingResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.Invoice;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.PaymentMethod;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.InvoiceRepository;
import ra.demo.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final InvoiceRepository invoiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final PatientAccountProvisioningService provisioningService;
    private final PublicBookingService publicBookingService;
    private final AuditLogService auditLogService;

    @Value("${app.payment.webhook-secret:medcare-demo-webhook-secret}")
    private String webhookSecret = "medcare-demo-webhook-secret";

    @Value("${app.payment.demo-confirm-enabled:true}")
    private boolean demoConfirmEnabled = true;

    /**
     * Flow A: Confirm Online QR Transfer payment (via valid webhook secret or demo test endpoint).
     * Transitions Invoice -> PAID, Appointment -> CONFIRMED, and provisions patient account inside the same transaction.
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

        if (invoice.getPaymentMethod() != PaymentMethod.QR_TRANSFER) {
            throw new ApiException("Hóa đơn này thuộc phương thức thanh toán tiền mặt tại quầy, không thể xác nhận qua QR Online");
        }

        Appointment appointment = invoice.getAppointment();

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            ProvisionedAccountResponse existing = provisioningService.provisionForPaidAppointment(appointment, invoice);
            return publicBookingService.toBookingResponse(appointment, invoice, existing);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.EXPIRED_CANCELLED
                || appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ApiException("Hóa đơn đã bị hủy hoặc quá hạn thanh toán 15 phút. Vui lòng đặt lịch mới.");
        }

        if (appointment.getPaymentExpiresAt() != null && appointment.getPaymentExpiresAt().isBefore(LocalDateTime.now())) {
            appointment.setStatus(AppointmentStatus.EXPIRED_CANCELLED);
            invoice.setStatus(InvoiceStatus.CANCELLED);
            appointmentRepository.save(appointment);
            invoiceRepository.save(invoice);
            throw new ApiException("Hóa đơn đã quá thời hạn giữ chỗ 15 phút và bị hủy tự động. Vui lòng đặt lịch mới.");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(LocalDateTime.now());
        appointment.setStatus(AppointmentStatus.CONFIRMED);

        invoiceRepository.save(invoice);
        appointmentRepository.save(appointment);

        ProvisionedAccountResponse account = provisioningService.provisionForPaidAppointment(appointment, invoice);

        auditLogService.log(
                "CONFIRM_ONLINE_QR_PAYMENT",
                demoMode ? "demo-webhook" : "payment-webhook",
                "Invoice",
                invoice.getId(),
                "Xác nhận thanh toán QR Online cho hóa đơn " + invoice.getInvoiceCode()
                        + " (Mã đặt lịch: " + appointment.getBookingCode() + ")"
        );
        log.info("Confirmed ONLINE QR payment for invoiceCode={}, bookingCode={}",
                invoice.getInvoiceCode(), appointment.getBookingCode());

        return publicBookingService.toBookingResponse(appointment, invoice, account);
    }

    /**
     * Flow B: Receptionist / Admin confirms Counter Cash payment.
     * Transitions Invoice -> PAID (with confirmedBy = cashier), Appointment -> CONFIRMED,
     * and immediately provisions/links the patient account so staff can hand credentials to the patient.
     */
    @Transactional
    public PublicBookingResponse confirmCounterCashPayment(String bookingOrInvoiceCode, String cashierUsername) {
        User cashier = userRepository.findByUsername(cashierUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản thu ngân"));

        String trimmed = bookingOrInvoiceCode == null ? "" : bookingOrInvoiceCode.trim();
        Invoice invoice = invoiceRepository.findByAppointmentBookingCode(trimmed)
                .or(() -> invoiceRepository.findByInvoiceCode(trimmed))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu hẹn hoặc hóa đơn: " + trimmed));

        Appointment appointment = invoice.getAppointment();

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            ProvisionedAccountResponse existing = provisioningService.provisionForPaidAppointment(appointment, invoice);
            return publicBookingService.toBookingResponse(appointment, invoice, existing);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.EXPIRED_CANCELLED) {
            throw new ApiException("Phiếu đặt lịch này đã bị hủy, không thể xác nhận thu tiền");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setConfirmedBy(cashier);
        invoice.setPaidAt(LocalDateTime.now());
        appointment.setStatus(AppointmentStatus.CONFIRMED);

        invoiceRepository.save(invoice);
        appointmentRepository.save(appointment);

        ProvisionedAccountResponse account = provisioningService.provisionForPaidAppointment(appointment, invoice);

        auditLogService.log(
                "CONFIRM_COUNTER_CASH_PAYMENT",
                cashier.getUsername(),
                "Invoice",
                invoice.getId(),
                "Thu ngân xác nhận thu tiền mặt cho hóa đơn " + invoice.getInvoiceCode()
                        + " (Mã đặt lịch: " + appointment.getBookingCode() + ")"
        );
        log.info("Confirmed COUNTER CASH payment for invoiceCode={} by cashier={}",
                invoice.getInvoiceCode(), cashier.getUsername());

        return publicBookingService.toBookingResponse(appointment, invoice, account);
    }

    @Transactional(readOnly = true)
    public List<PublicBookingResponse> searchCounterBookings(String query, InvoiceStatus status) {
        return invoiceRepository.searchInvoices(query, status).stream()
                .map(inv -> publicBookingService.toBookingResponse(inv.getAppointment(), inv, null))
                .collect(Collectors.toList());
    }
}
