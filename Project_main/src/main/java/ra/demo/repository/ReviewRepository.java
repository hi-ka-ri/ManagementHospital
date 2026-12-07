package ra.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.Review;
import ra.demo.model.entity.User;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    // Kiểm tra bệnh nhân đã review lịch khám này chưa
    boolean existsByAppointment(Appointment appointment);

    // Toàn bộ đánh giá của một bác sĩ
    Page<Review> findByDoctor(User doctor, Pageable pageable);

    // Toàn bộ đánh giá của một bệnh nhân
    Page<Review> findByPatient(User patient, Pageable pageable);

    // Điểm trung bình của bác sĩ
    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.doctor = :doctor")
    Double averageRatingByDoctor(@Param("doctor") User doctor);

    // Số lượng review của bác sĩ
    long countByDoctor(User doctor);
}
