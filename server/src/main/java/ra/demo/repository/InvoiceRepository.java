package ra.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.Invoice;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.InvoiceType;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    Optional<Invoice> findByInvoiceCode(String invoiceCode);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    Optional<Invoice> findByAppointmentIdAndInvoiceType(Long appointmentId, InvoiceType invoiceType);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    List<Invoice> findByAppointmentIdOrderByCreatedAtAsc(Long appointmentId);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    Optional<Invoice> findByAppointmentBookingCodeAndInvoiceType(String bookingCode, InvoiceType invoiceType);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    Optional<Invoice> findFirstByAppointmentBookingCodeOrderByCreatedAtAsc(String bookingCode);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    Optional<Invoice> findByMedicalRecordId(Long medicalRecordId);

    @EntityGraph(attributePaths = {"appointment", "appointment.doctor", "appointment.specialty", "appointment.patient", "medicalRecord", "confirmedBy"})
    @Query("SELECT i FROM Invoice i JOIN i.appointment a WHERE " +
           "(:status IS NULL OR i.status = :status) AND " +
           "(:query IS NULL OR :query = '' OR " +
           "LOWER(COALESCE(a.bookingCode, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(COALESCE(a.guestPhone, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(COALESCE(a.guestFullName, '')) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY i.createdAt DESC")
    List<Invoice> searchInvoices(@Param("query") String query, @Param("status") InvoiceStatus status);
}
