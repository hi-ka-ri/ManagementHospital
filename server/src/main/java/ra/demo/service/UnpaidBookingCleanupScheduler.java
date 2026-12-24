package ra.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.model.entity.Appointment;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.InvoiceType;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.InvoiceRepository;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class UnpaidBookingCleanupScheduler {

    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;

    /**
     * Runs every 1 minute: scans ONLINE bookings in PENDING_PAYMENT past their 15-minute
     * payment_expires_at deadline, marks them EXPIRED_CANCELLED + Invoice CANCELLED,
     * releases the 30-minute slot, and NEVER provisions a patient account.
     */
    @Scheduled(fixedRate = 60_000)
    @Transactional
    public int cancelExpiredUnpaidOnlineBookings() {
        LocalDateTime now = LocalDateTime.now();
        List<Appointment> expired = appointmentRepository.findByStatusAndPaymentExpiresAtBefore(
                AppointmentStatus.PENDING_PAYMENT, now
        );
        if (expired.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (Appointment appointment : expired) {
            appointment.setStatus(AppointmentStatus.EXPIRED_CANCELLED);
            appointmentRepository.save(appointment);

            invoiceRepository.findByAppointmentIdAndInvoiceType(appointment.getId(), InvoiceType.CONSULTATION)
                    .ifPresent(invoice -> {
                        if (invoice.getStatus() == InvoiceStatus.UNPAID) {
                            invoice.setStatus(InvoiceStatus.CANCELLED);
                            invoiceRepository.save(invoice);
                        }
                    });
            count++;
        }

        log.info("Auto-cancelled {} expired PENDING_PAYMENT appointment(s) and released their slots.", count);
        return count;
    }
}
