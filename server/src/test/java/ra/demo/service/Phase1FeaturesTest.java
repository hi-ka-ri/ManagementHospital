package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.request.DoctorLeaveRequest;
import ra.demo.model.dto.request.DoctorScheduleRequest;
import ra.demo.model.dto.response.GatewayCheckoutResponse;
import ra.demo.model.entity.*;
import ra.demo.model.enums.*;
import ra.demo.repository.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Phase1FeaturesTest {

    @Mock DoctorScheduleRepository scheduleRepository;
    @Mock DoctorLeaveRepository leaveRepository;
    @Mock UserRepository userRepository;
    @Mock AuditLogService auditLogService;
    @Mock SupplierRepository supplierRepository;
    @Mock MedicineRepository medicineRepository;
    @Mock MedicineBatchRepository batchRepository;
    @Mock StockTransactionRepository transactionRepository;
    @Mock AppointmentRepository appointmentRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock MedicalRecordRepository medicalRecordRepository;
    @Mock DoctorProfileRepository doctorProfileRepository;
    @Mock PatientAccountProvisioningService provisioningService;
    @Mock PublicBookingService publicBookingService;

    // ===== F05: DOCTOR SCHEDULES & LEAVES =====

    @Test
    void doctorSchedule_shouldGenerateSlotsFromShiftAndExcludePartialAndFullDayLeaves() {
        DoctorScheduleService service = new DoctorScheduleService(
                scheduleRepository, leaveRepository, userRepository, auditLogService
        );
        User doctor = User.builder().id(10L).role(RoleName.DOCTOR).fullName("BS An").build();
        LocalDate monday = LocalDate.of(2027, 1, 4); // Monday (dayOfWeek = 1)

        when(scheduleRepository.existsByDoctorId(10L)).thenReturn(true);
        when(scheduleRepository.findByDoctorIdAndDayOfWeekAndActiveTrueOrderByStartTimeAsc(10L, 1))
                .thenReturn(List.of(
                        DoctorSchedule.builder().doctor(doctor).dayOfWeek(1)
                                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(10, 0)).active(true).build()
                ));
        when(leaveRepository.findByDoctorIdAndLeaveDateOrderByStartTimeAsc(10L, monday))
                .thenReturn(List.of(
                        DoctorLeave.builder().doctor(doctor).leaveDate(monday)
                                .startTime(LocalTime.of(8, 30)).endTime(LocalTime.of(9, 30)).reason("Hội chẩn").build()
                ));

        List<LocalTime> slots = service.generateShiftSlotsForDate(10L, monday);
        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(9, 30)), slots);

        // Full-day leave removes all slots
        when(leaveRepository.findByDoctorIdAndLeaveDateOrderByStartTimeAsc(10L, monday))
                .thenReturn(List.of(DoctorLeave.builder().doctor(doctor).leaveDate(monday).reason("Nghỉ phép").build()));
        assertTrue(service.generateShiftSlotsForDate(10L, monday).isEmpty());
    }

    @Test
    void doctorSchedule_shouldRejectOverlappingShifts() {
        DoctorScheduleService service = new DoctorScheduleService(
                scheduleRepository, leaveRepository, userRepository, auditLogService
        );
        User doctor = User.builder().id(10L).role(RoleName.DOCTOR).fullName("BS An").build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(doctor));

        List<DoctorScheduleRequest> overlapping = List.of(
                DoctorScheduleRequest.builder().dayOfWeek(1).startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(10, 0)).active(true).build(),
                DoctorScheduleRequest.builder().dayOfWeek(1).startTime(LocalTime.of(9, 30)).endTime(LocalTime.of(11, 30)).active(true).build()
        );
        assertThrows(ApiException.class, () -> service.replaceSchedules(10L, overlapping, "admin"));
        verify(scheduleRepository, never()).deleteByDoctorId(anyLong());
    }

    @Test
    void doctorSchedule_shouldRejectPastLeaveDate() {
        DoctorScheduleService service = new DoctorScheduleService(
                scheduleRepository, leaveRepository, userRepository, auditLogService
        );
        User doctor = User.builder().id(10L).role(RoleName.DOCTOR).fullName("BS An").build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(doctor));

        DoctorLeaveRequest pastLeave = DoctorLeaveRequest.builder()
                .leaveDate(LocalDate.now().minusDays(1))
                .reason("Nghỉ cũ")
                .build();
        assertThrows(ApiException.class, () -> service.addLeave(10L, pastLeave, "doctor1"));
    }

    @Test
    void inventoryService_syncExpiredBatches_shouldMarkExpiredAndRecalculateMedicineStock() {
        InventoryService service = new InventoryService(
                supplierRepository, medicineRepository, batchRepository, transactionRepository, auditLogService
        );
        Medicine med = Medicine.builder().id(7L).name("Vitamin C").unit("Viên").quantity(40).price(1000).minStock(10).build();
        MedicineBatch expired = MedicineBatch.builder()
                .id(11L).medicine(med).batchNumber("LOT-EX")
                .manufactureDate(LocalDate.now().minusYears(1)).expiryDate(LocalDate.now().minusDays(1))
                .quantityInitial(20).quantityRemaining(20).status(BatchStatus.ACTIVE).build();

        when(batchRepository.findExpiringOrExpiredBatches(any(LocalDate.class))).thenReturn(List.of(expired));
        when(medicineRepository.findById(7L)).thenReturn(Optional.of(med));
        when(batchRepository.sumAvailableNonExpiredStock(eq(7L), any(LocalDate.class))).thenReturn(20);

        int count = service.syncExpiredBatches();
        assertEquals(1, count);
        assertEquals(BatchStatus.EXPIRED, expired.getStatus());
        assertEquals(20, med.getQuantity());
    }

    // ===== F08: FEFO INVENTORY =====

    @Test
    void fefoDeduct_shouldDeductEarliestExpiryFirstAndBlockExpiredBatch() {
        InventoryService service = new InventoryService(
                supplierRepository, medicineRepository, batchRepository, transactionRepository, auditLogService
        );
        Medicine med = Medicine.builder().id(5L).name("Paracetamol 500mg").unit("Viên").quantity(30).price(2000).minStock(20).build();
        LocalDate today = LocalDate.now();

        MedicineBatch expiredBatch = MedicineBatch.builder()
                .id(1L).medicine(med).batchNumber("LOT-EXP")
                .manufactureDate(today.minusYears(1)).expiryDate(today.minusDays(2))
                .quantityInitial(50).quantityRemaining(50).status(BatchStatus.ACTIVE).build();
        MedicineBatch nearBatch = MedicineBatch.builder()
                .id(2L).medicine(med).batchNumber("LOT-NEAR")
                .manufactureDate(today.minusMonths(10)).expiryDate(today.plusDays(20))
                .quantityInitial(10).quantityRemaining(10).status(BatchStatus.ACTIVE).build();
        MedicineBatch farBatch = MedicineBatch.builder()
                .id(3L).medicine(med).batchNumber("LOT-FAR")
                .manufactureDate(today.minusMonths(2)).expiryDate(today.plusDays(180))
                .quantityInitial(20).quantityRemaining(20).status(BatchStatus.ACTIVE).build();

        when(batchRepository.existsByMedicineId(5L)).thenReturn(true);
        when(batchRepository.findByMedicineIdOrderByExpiryDateAsc(5L)).thenReturn(List.of(expiredBatch, nearBatch, farBatch));
        when(batchRepository.findFefoAvailableBatchesForUpdate(eq(5L), eq(BatchStatus.ACTIVE), any(LocalDate.class)))
                .thenReturn(List.of(nearBatch, farBatch));

        service.deductStockFefo(med, 14, "APPOINTMENT", 100L, "doctor1");

        // Expired batch marked EXPIRED and untouched
        assertEquals(BatchStatus.EXPIRED, expiredBatch.getStatus());
        assertEquals(50, expiredBatch.getQuantityRemaining());

        // Near batch fully depleted first (10), remaining 4 taken from far batch (20 -> 16)
        assertEquals(0, nearBatch.getQuantityRemaining());
        assertEquals(BatchStatus.DEPLETED, nearBatch.getStatus());
        assertEquals(16, farBatch.getQuantityRemaining());
        assertEquals(BatchStatus.ACTIVE, farBatch.getStatus());
        assertEquals(16, med.getQuantity());
        verify(transactionRepository, times(2)).save(any(StockTransaction.class));
    }

    @Test
    void fefoDeduct_shouldRejectWhenOnlyExpiredStockRemains() {
        InventoryService service = new InventoryService(
                supplierRepository, medicineRepository, batchRepository, transactionRepository, auditLogService
        );
        Medicine med = Medicine.builder().id(6L).name("Amoxicillin 500mg").unit("Viên").quantity(20).price(5000).minStock(20).build();
        LocalDate today = LocalDate.now();
        MedicineBatch expiredBatch = MedicineBatch.builder()
                .id(9L).medicine(med).batchNumber("LOT-OLD")
                .manufactureDate(today.minusYears(2)).expiryDate(today.minusDays(1))
                .quantityInitial(20).quantityRemaining(20).status(BatchStatus.ACTIVE).build();

        when(batchRepository.existsByMedicineId(6L)).thenReturn(true);
        when(batchRepository.findByMedicineIdOrderByExpiryDateAsc(6L)).thenReturn(List.of(expiredBatch));
        when(batchRepository.findFefoAvailableBatchesForUpdate(eq(6L), eq(BatchStatus.ACTIVE), any(LocalDate.class)))
                .thenReturn(List.of());

        assertThrows(ApiException.class, () -> service.deductStockFefo(med, 5, "APPOINTMENT", 101L, "doctor1"));
        assertEquals(BatchStatus.EXPIRED, expiredBatch.getStatus());
    }

    // ===== F06: VNPAY/MOMO HMAC & VIETNAMESE PDF INVOICE =====

    @Test
    void paymentGateway_shouldVerifyValidHmacAndRejectTamperedSignatureForVnPayAndMoMo() {
        PaymentGatewayService gateway = new PaymentGatewayService();
        Invoice inv = Invoice.builder()
                .invoiceCode("INV-20261224-ABCDE")
                .amount(250000.0)
                .status(InvoiceStatus.UNPAID)
                .build();

        // VNPay HMAC-SHA512
        GatewayCheckoutResponse vnp = gateway.buildVnPaySandboxCheckout(inv, "127.0.0.1");
        assertTrue(vnp.getPaymentUrl().contains("vnp_SecureHash="));
        assertEquals("INV-20261224-ABCDE", gateway.verifyVnPayIpnAndExtractInvoiceCode(vnp.getSandboxIpnPayload()));

        Map<String, String> tamperedVnp = new HashMap<>(vnp.getSandboxIpnPayload());
        tamperedVnp.put("vnp_Amount", "100");
        assertThrows(ForbiddenException.class, () -> gateway.verifyVnPayIpnAndExtractInvoiceCode(tamperedVnp));

        // MoMo HMAC-SHA256
        GatewayCheckoutResponse momo = gateway.buildMoMoSandboxCheckout(inv);
        assertEquals("INV-20261224-ABCDE", gateway.verifyMoMoIpnAndExtractInvoiceCode(momo.getSandboxIpnPayload()));

        Map<String, String> tamperedMoMo = new HashMap<>(momo.getSandboxIpnPayload());
        tamperedMoMo.put("signature", "0000deadbeef");
        assertThrows(ForbiddenException.class, () -> gateway.verifyMoMoIpnAndExtractInvoiceCode(tamperedMoMo));
    }

    @Test
    void paymentService_shouldRejectVnPayIpnWhenAmountMismatchesInvoice() {
        PaymentGatewayService gateway = new PaymentGatewayService();
        PaymentService paymentService = new PaymentService(
                invoiceRepository, appointmentRepository, userRepository,
                provisioningService, publicBookingService, gateway, auditLogService, null
        );
        Invoice realInv = Invoice.builder()
                .id(1L).invoiceCode("INV-20261224-AMT01").amount(250000.0)
                .invoiceType(InvoiceType.CONSULTATION).status(InvoiceStatus.UNPAID).build();
        Invoice wrongAmtInv = Invoice.builder()
                .invoiceCode("INV-20261224-AMT01").amount(10000.0).build();

        // Validly signed IPN for 10,000 VND against a 250,000 VND invoice
        GatewayCheckoutResponse wrongSigned = gateway.buildVnPaySandboxCheckout(wrongAmtInv, "127.0.0.1");
        when(invoiceRepository.findByInvoiceCode("INV-20261224-AMT01")).thenReturn(Optional.of(realInv));

        assertThrows(ApiException.class, () -> paymentService.confirmVnPayIpn(wrongSigned.getSandboxIpnPayload()));
    }

    @Test
    void pdfInvoiceService_shouldGenerateValidVietnamesePdfBytesAndCombinedPdf() {
        PdfInvoiceService pdfService = new PdfInvoiceService(
                appointmentRepository, invoiceRepository, medicalRecordRepository, doctorProfileRepository
        );
        Specialty spec = Specialty.builder().id(1L).name("Tai – Mũi – Họng").roomNumber("Phòng 201").consultationFee(220000.0).build();
        User doctor = User.builder().id(2L).fullName("BS Nguyễn Văn An").build();
        Appointment appt = Appointment.builder()
                .id(10L).bookingCode("BK-20261224-XY12").doctor(doctor).specialty(spec)
                .guestFullName("Trần Thị Hồng Nhung").guestPhone("0912345678")
                .appointmentTime(LocalDateTime.of(2026, 12, 25, 9, 0))
                .build();
        Medicine med = Medicine.builder().id(1L).name("Augmentin 1g").unit("Viên").price(25000.0).build();
        MedicalRecord record = MedicalRecord.builder()
                .id(77L).appointment(appt).diagnosis("Viêm xoang cấp")
                .prescribedMedicines(List.of(
                        PrescribedMedicine.builder().medicine(med).quantity(10).instruction("Uống sáng 1 viên, tối 1 viên sau ăn").build()
                ))
                .build();
        Invoice consultInvoice = Invoice.builder()
                .id(4L).invoiceCode("INV-20261224-11111")
                .appointment(appt).invoiceType(InvoiceType.CONSULTATION)
                .consultationFee(220000.0).medicineFee(0.0).amount(220000.0)
                .paymentMethod(PaymentMethod.QR_TRANSFER).paymentGateway(PaymentGateway.VIETQR)
                .status(InvoiceStatus.PAID).createdAt(LocalDateTime.now()).paidAt(LocalDateTime.now())
                .build();
        Invoice medInvoice = Invoice.builder()
                .id(5L).invoiceCode("INV-MED-20261224-99999")
                .appointment(appt).medicalRecord(record)
                .invoiceType(InvoiceType.MEDICINE)
                .consultationFee(0.0).medicineFee(250000.0).amount(250000.0)
                .paymentMethod(PaymentMethod.QR_TRANSFER).paymentGateway(PaymentGateway.VNPAY)
                .status(InvoiceStatus.PAID)
                .createdAt(LocalDateTime.now()).paidAt(LocalDateTime.now())
                .build();

        when(invoiceRepository.findByInvoiceCode("INV-MED-20261224-99999")).thenReturn(Optional.of(medInvoice));
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());

        byte[] pdfBytes = pdfService.generateInvoicePdf("INV-MED-20261224-99999", null);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 1500, "Generated PDF should contain embedded Vietnamese font & content");
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));

        // Combined PDF (Consultation + Medicine)
        when(appointmentRepository.findById(10L)).thenReturn(Optional.of(appt));
        when(invoiceRepository.findByAppointmentIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(consultInvoice, medInvoice));
        when(medicalRecordRepository.findByAppointmentId(10L)).thenReturn(Optional.of(record));

        byte[] combinedPdf = pdfService.generateCombinedAppointmentPdf(10L, null);
        assertNotNull(combinedPdf);
        assertTrue(combinedPdf.length > 1500);
        assertEquals("%PDF-", new String(combinedPdf, 0, 5, StandardCharsets.US_ASCII));
    }
}
