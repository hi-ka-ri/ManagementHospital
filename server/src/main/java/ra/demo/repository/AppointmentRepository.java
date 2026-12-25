package ra.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    boolean existsByDoctorAndAppointmentTimeAndStatusIn(User doctor, LocalDateTime appointmentTime,
                                                        Collection<AppointmentStatus> statuses);

    boolean existsByPatientAndAppointmentTimeAndStatusIn(User patient, LocalDateTime appointmentTime,
                                                         Collection<AppointmentStatus> statuses);

    boolean existsByGuestPhoneAndAppointmentTimeAndStatusIn(String guestPhone, LocalDateTime appointmentTime,
                                                            Collection<AppointmentStatus> statuses);

    boolean existsByGuestPhoneAndStatusIn(String guestPhone, Collection<AppointmentStatus> statuses);

    @EntityGraph(attributePaths = {"doctor", "specialty", "patient"})
    Optional<Appointment> findByBookingCode(String bookingCode);

    List<Appointment> findByStatusAndPaymentExpiresAtBefore(AppointmentStatus status, LocalDateTime cutoff);

    @EntityGraph(attributePaths = {"patient", "doctor", "specialty"})
    List<Appointment> findByDoctorIdAndStatusInOrderByAppointmentTimeAsc(Long doctorId, Collection<AppointmentStatus> statuses);

    @EntityGraph(attributePaths = {"patient", "doctor", "specialty"})
    List<Appointment> findByDoctorIdAndAppointmentTimeBetweenAndStatusIn(
            Long doctorId, LocalDateTime from, LocalDateTime to, Collection<AppointmentStatus> statuses);

    @EntityGraph(attributePaths = {"patient", "doctor", "specialty"})
    List<Appointment> findByAppointmentTimeBetweenAndStatusIn(
            LocalDateTime from, LocalDateTime to, Collection<AppointmentStatus> statuses);

    boolean existsByBookingCode(String bookingCode);

    Page<Appointment> findByPatient(User patient, Pageable pageable);

    Page<Appointment> findByDoctor(User doctor, Pageable pageable);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findByDoctorIdOrderByAppointmentTimeDesc(Long doctorId);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findByDoctorIdAndAppointmentTimeBetweenOrderByAppointmentTimeAsc(
            Long doctorId, LocalDateTime from, LocalDateTime to);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findByPatientIdOrderByAppointmentTimeDesc(Long patientId);

    long countByDoctorIdAndStatus(Long doctorId, AppointmentStatus status);

    // Lọc theo status
    Page<Appointment> findByStatus(AppointmentStatus status, Pageable pageable);

    // Lọc theo bác sĩ và khoảng ngày
    Page<Appointment> findByDoctorAndAppointmentTimeBetween(User doctor, LocalDateTime from, LocalDateTime to, Pageable pageable);

    // Lọc nâng cao: status + khoảng ngày (admin/doctor)
    @Query("SELECT a FROM Appointment a WHERE " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:doctorId IS NULL OR a.doctor.id = :doctorId) AND " +
           "(:patientId IS NULL OR a.patient.id = :patientId) AND " +
           "(:from IS NULL OR a.appointmentTime >= :from) AND " +
           "(:to IS NULL OR a.appointmentTime <= :to)")
    Page<Appointment> filterAppointments(
            @Param("status") AppointmentStatus status,
            @Param("doctorId") Long doctorId,
            @Param("patientId") Long patientId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    // Lịch hôm nay của bác sĩ

    // Lịch hôm nay toàn hệ thống (Admin)
    Page<Appointment> findByAppointmentTimeBetween(LocalDateTime from, LocalDateTime to, Pageable pageable);

    // Danh sách bệnh nhân từng khám với doctor (dùng distinct, bỏ qua lịch guest chưa có tài khoản)
    @Query("SELECT DISTINCT a.patient FROM Appointment a WHERE a.doctor = :doctor AND a.patient IS NOT NULL")
    List<User> findDistinctPatientsByDoctor(@Param("doctor") User doctor);

    // Lịch sắp tới của bệnh nhân
    Page<Appointment> findByPatientAndAppointmentTimeAfterAndStatusIn(
            User patient, LocalDateTime now, Collection<AppointmentStatus> statuses, Pageable pageable);

    // Đếm cho dashboard
    long countByDoctor(User doctor);

    long countByDoctorAndStatus(User doctor, AppointmentStatus status);

    long countByDoctorAndAppointmentTimeBetween(User doctor, LocalDateTime from, LocalDateTime to);

    // ===== ADMIN DASHBOARD =====
    long countByStatus(AppointmentStatus status);

    long countByAppointmentTimeBetween(LocalDateTime from, LocalDateTime to);

    @Query("SELECT MONTH(a.appointmentTime), COUNT(a) FROM Appointment a " +
           "WHERE YEAR(a.appointmentTime) = :year GROUP BY MONTH(a.appointmentTime) ORDER BY MONTH(a.appointmentTime)")
    List<Object[]> countByMonthInYear(@Param("year") int year);

    @Query("SELECT a.doctor, COUNT(a) AS cnt FROM Appointment a GROUP BY a.doctor ORDER BY cnt DESC")
    Page<Object[]> findTopDoctors(Pageable pageable);
}

