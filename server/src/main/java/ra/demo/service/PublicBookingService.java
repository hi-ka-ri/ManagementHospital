package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.PublicBookingRequest;
import ra.demo.model.dto.response.ProvisionedAccountResponse;
import ra.demo.model.dto.response.PublicBookingResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.*;
import ra.demo.repository.*;
import ra.demo.service.impl.AppointmentServiceImpl;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PublicBookingService {

    private static final int ONLINE_PAYMENT_HOLD_MINUTES = 15;
    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SpecialtyRepository specialtyRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final PublicClinicService publicClinicService;

    @Value("${app.vietqr.bank-id:MB}")
    private String vietQrBankId = "MB";

    @Value("${app.vietqr.account-no:0901234567}")
    private String vietQrAccountNo = "0901234567";

    @Value("${app.vietqr.account-name:PHONG KHAM DA KHOA MEDCARE}")
    private String vietQrAccountName = "PHONG KHAM DA KHOA MEDCARE";

    /**
     * Public guest booking: acquires PESSIMISTIC_WRITE lock on doctor row to prevent
     * concurrent double-booking, creates Appointment + UNPAID Invoice, and NEVER creates a patient account yet.
     */
    @Transactional
    public PublicBookingResponse createPublicBooking(PublicBookingRequest req) {
        validateBookingAndPaymentPair(req.getBookingType(), req.getPaymentMethod());

        LocalDateTime slotTime = req.getAppointmentTime().withSecond(0).withNano(0);
        if (!slotTime.isAfter(LocalDateTime.now())) {
            throw new ApiException("Vui lòng chọn khung giờ khám ở tương lai");
        }
        if (!publicClinicService.isValidSlotForDoctor(req.getDoctorId(), slotTime)) {
            throw new ApiException("Khung giờ khám không nằm trong ca làm việc khả dụng hoặc bác sĩ đang nghỉ phép vào ngày này");
        }

        Specialty specialty = specialtyRepository.findById(req.getSpecialtyId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyên khoa"));
        if (!specialty.isActive()) {
            throw new ApiException("Chuyên khoa này hiện tạm ngưng tiếp nhận");
        }

        // Acquire PESSIMISTIC_WRITE lock on doctor to serialize concurrent bookings for the same doctor
        User doctor = userRepository.findByIdForUpdate(req.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));
        if (doctor.getRole() != RoleName.DOCTOR || !doctor.isActive()) {
            throw new ApiException("Bác sĩ được chọn hiện không khả dụng");
        }

        Optional<DoctorProfile> doctorProfile = doctorProfileRepository.findByUserId(doctor.getId());
        if (doctorProfile.isPresent() && !doctorProfile.get().getSpecialty().getId().equals(specialty.getId())) {
            throw new ApiException("Bác sĩ được chọn không thuộc chuyên khoa đã chọn");
        }

        // Check doctor slot conflict across all active/held statuses
        if (appointmentRepository.existsByDoctorAndAppointmentTimeAndStatusIn(
                doctor, slotTime, AppointmentServiceImpl.ACTIVE_BOOKING_STATUSES)) {
            throw new ConflictException("Khung giờ này của bác sĩ đã có người đặt hoặc đang được giữ chỗ. Vui lòng chọn giờ khác.");
        }

        String normalizedPhone = req.getPhone().trim();
        if (appointmentRepository.existsByGuestPhoneAndAppointmentTimeAndStatusIn(
                normalizedPhone, slotTime, AppointmentServiceImpl.ACTIVE_BOOKING_STATUSES)) {
            throw new ConflictException("Số điện thoại này đã có lịch khám khác vào cùng khung giờ.");
        }

        double fee = doctorProfile.map(DoctorProfile::resolveConsultationFee)
                .orElse(specialty.getConsultationFee());

        String bookingCode = generateUniqueBookingCode();
        String invoiceCode = generateUniqueInvoiceCode();
        LocalDateTime now = LocalDateTime.now();

        boolean isOnlineQr = req.getBookingType() == BookingType.ONLINE;
        AppointmentStatus initialStatus = isOnlineQr
                ? AppointmentStatus.PENDING_PAYMENT
                : AppointmentStatus.PENDING_COUNTER;
        LocalDateTime paymentExpiresAt = isOnlineQr
                ? now.plusMinutes(ONLINE_PAYMENT_HOLD_MINUTES)
                : null;

        Appointment appointment = appointmentRepository.save(Appointment.builder()
                .patient(null) // Explicitly null until invoice transitions to PAID
                .doctor(doctor)
                .specialty(specialty)
                .bookingCode(bookingCode)
                .appointmentTime(slotTime)
                .status(initialStatus)
                .symptomDescription(req.getSymptoms().trim())
                .bookingType(req.getBookingType())
                .paymentMethod(req.getPaymentMethod())
                .paymentExpiresAt(paymentExpiresAt)
                .guestFullName(req.getFullName().trim())
                .guestPhone(normalizedPhone)
                .guestCccd(req.getCccd().trim())
                .guestDateOfBirth(req.getDateOfBirth())
                .guestGender(req.getGender().trim())
                .guestEmail(req.getEmail() != null && !req.getEmail().isBlank() ? req.getEmail().trim() : null)
                .build());

        String transferContent = isOnlineQr ? ("MEDCARE " + invoiceCode) : null;
        String qrPayload = isOnlineQr
                ? buildVietQrUrl(fee, transferContent)
                : ("CHECKIN|" + bookingCode + "|" + invoiceCode);

        Invoice invoice = invoiceRepository.save(Invoice.builder()
                .invoiceCode(invoiceCode)
                .appointment(appointment)
                .invoiceType(InvoiceType.CONSULTATION)
                .consultationFee(fee)
                .medicineFee(0.0)
                .amount(fee)
                .paymentMethod(req.getPaymentMethod())
                .paymentGateway(isOnlineQr ? PaymentGateway.VIETQR : PaymentGateway.CASH)
                .status(InvoiceStatus.UNPAID)
                .qrPayload(qrPayload)
                .transferContent(transferContent)
                .createdAt(now)
                .build());

        return toBookingResponse(appointment, invoice, null);
    }

    @Transactional(readOnly = true)
    public PublicBookingResponse getBookingByCode(String code) {
        String trimmed = code == null ? "" : code.trim();
        Invoice invoice = invoiceRepository.findByInvoiceCode(trimmed)
                .or(() -> invoiceRepository.findByAppointmentBookingCodeAndInvoiceType(trimmed, InvoiceType.CONSULTATION))
                .or(() -> invoiceRepository.findFirstByAppointmentBookingCodeOrderByCreatedAtAsc(trimmed))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu đặt lịch hoặc hóa đơn với mã: " + trimmed));

        return toBookingResponse(invoice.getAppointment(), invoice, null);
    }

    public PublicBookingResponse toBookingResponse(Appointment a, Invoice inv, ProvisionedAccountResponse provisionedAccount) {
        String roomNumber = a.getSpecialty() != null ? a.getSpecialty().getRoomNumber() : null;
        if (a.getDoctor() != null) {
            roomNumber = doctorProfileRepository.findByUserId(a.getDoctor().getId())
                    .map(DoctorProfile::resolveRoomNumber)
                    .orElse(roomNumber);
        }

        String notice;
        if (inv.getInvoiceType() == InvoiceType.MEDICINE) {
            notice = inv.getStatus() == InvoiceStatus.PAID
                    ? "Hóa đơn tiền thuốc kê đơn đã thanh toán thành công. Quý khách có thể tải hóa đơn PDF và nhận thuốc tại quầy dược."
                    : "Hóa đơn tiền thuốc kê đơn theo bệnh án. Quý khách có thể thanh toán trực tuyến (VietQR / VNPay / MoMo) hoặc thanh toán tiền mặt tại quầy.";
        } else if (inv.getStatus() == InvoiceStatus.PAID) {
            notice = "Hóa đơn đã thanh toán thành công và lịch hẹn đã được xác nhận. Tài khoản bệnh nhân đã sẵn sàng để đăng nhập.";
        } else if (inv.getStatus() == InvoiceStatus.CANCELLED || a.getStatus() == AppointmentStatus.EXPIRED_CANCELLED) {
            notice = "Lịch hẹn đã hết hạn thanh toán và bị hủy tự động. Khung giờ đã được giải phóng.";
        } else if (a.getBookingType() == BookingType.ONLINE) {
            notice = "Vui lòng quét mã QR để thanh toán trong vòng 15 phút. Tài khoản bệnh nhân chỉ được cấp ngay sau khi hệ thống xác nhận đã thanh toán.";
        } else {
            notice = "Vui lòng đến quầy lễ tân trước giờ hẹn 15 phút để thanh toán tiền mặt. Tài khoản theo dõi hồ sơ bệnh án sẽ được cấp ngay sau khi quầy xác nhận thanh toán.";
        }

        return PublicBookingResponse.builder()
                .appointmentId(a.getId())
                .bookingCode(a.getBookingCode())
                .invoiceCode(inv.getInvoiceCode())
                .invoiceType(inv.getInvoiceType())
                .medicalRecordId(inv.getMedicalRecord() != null ? inv.getMedicalRecord().getId() : null)
                .appointmentStatus(a.getStatus())
                .invoiceStatus(inv.getStatus())
                .bookingType(a.getBookingType())
                .paymentMethod(inv.getPaymentMethod())
                .paymentGateway(inv.getPaymentGateway())
                .gatewayTxnRef(inv.getGatewayTxnRef())
                .consultationFee(inv.getConsultationFee())
                .medicineFee(inv.getMedicineFee())
                .amount(inv.getAmount())
                .specialtyId(a.getSpecialty() != null ? a.getSpecialty().getId() : null)
                .specialtyName(a.getSpecialty() != null ? a.getSpecialty().getName() : null)
                .roomNumber(roomNumber)
                .doctorId(a.getDoctor() != null ? a.getDoctor().getId() : null)
                .doctorName(a.getDoctor() != null ? a.getDoctor().getFullName() : null)
                .appointmentTime(a.getAppointmentTime())
                .paymentExpiresAt(a.getPaymentExpiresAt())
                .qrPayload(inv.getQrPayload())
                .transferContent(inv.getTransferContent())
                .guestFullName(a.getGuestFullName() != null ? a.getGuestFullName() : (a.getPatient() != null ? a.getPatient().getFullName() : null))
                .guestPhone(a.getGuestPhone() != null ? a.getGuestPhone() : (a.getPatient() != null ? a.getPatient().getPhone() : null))
                .guestCccd(a.getGuestCccd())
                .guestDateOfBirth(a.getGuestDateOfBirth())
                .guestGender(a.getGuestGender())
                .guestEmail(a.getGuestEmail())
                .symptomDescription(a.getSymptomDescription())
                .paidAt(inv.getPaidAt())
                .confirmedByName(inv.getConfirmedBy() != null ? inv.getConfirmedBy().getFullName() : null)
                .provisionedAccount(provisionedAccount)
                .notice(notice)
                .build();
    }

    private void validateBookingAndPaymentPair(BookingType bookingType, PaymentMethod paymentMethod) {
        if (bookingType == BookingType.ONLINE && paymentMethod != PaymentMethod.QR_TRANSFER) {
            throw new ApiException("Đặt lịch Online phải đi kèm phương thức thanh toán chuyển khoản QR (QR_TRANSFER)");
        }
        if (bookingType == BookingType.AT_COUNTER && paymentMethod != PaymentMethod.CASH) {
            throw new ApiException("Đặt lịch Tại quầy phải đi kèm phương thức thanh toán tiền mặt (CASH)");
        }
    }

    private String buildVietQrUrl(double amount, String transferContent) {
        long roundedAmount = Math.round(amount);
        String encodedInfo = URLEncoder.encode(transferContent, StandardCharsets.UTF_8);
        String encodedName = URLEncoder.encode(vietQrAccountName, StandardCharsets.UTF_8);
        return String.format("https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                vietQrBankId, vietQrAccountNo, roundedAmount, encodedInfo, encodedName);
    }

    private String generateUniqueBookingCode() {
        String datePart = LocalDateTime.now().format(CODE_DATE_FMT);
        for (int i = 0; i < 20; i++) {
            String code = "BK-" + datePart + "-" + randomAlphaNum(4);
            if (!appointmentRepository.existsByBookingCode(code)) {
                return code;
            }
        }
        return "BK-" + datePart + "-" + (System.currentTimeMillis() % 10000);
    }

    private String generateUniqueInvoiceCode() {
        String datePart = LocalDateTime.now().format(CODE_DATE_FMT);
        for (int i = 0; i < 20; i++) {
            String code = "INV-" + datePart + "-" + randomAlphaNum(5);
            if (invoiceRepository.findByInvoiceCode(code).isEmpty()) {
                return code;
            }
        }
        return "INV-" + datePart + "-" + (System.currentTimeMillis() % 100000);
    }

    private String randomAlphaNum(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(CODE_CHARS.charAt(SECURE_RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
