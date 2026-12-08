package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ra.demo.model.dto.request.ReviewRequest;
import ra.demo.model.dto.response.DoctorDetailResponse;
import ra.demo.model.dto.response.ReviewResponse;

public interface ReviewService {
    /** Bệnh nhân gửi đánh giá sau lịch khám COMPLETED */
    ReviewResponse submitReview(ReviewRequest request, String patientUsername);

    /** Xem tất cả đánh giá của một bác sĩ theo doctorId (có phân trang) */
    Page<ReviewResponse> getDoctorReviews(Long doctorId, Pageable pageable);

    /** Xem tất cả đánh giá của bệnh nhân (có phân trang) */
    Page<ReviewResponse> getMyReviews(String patientUsername, Pageable pageable);

    /** Bác sĩ xem đánh giá mà bệnh nhân gửi cho mình (dùng username) */
    Page<ReviewResponse> getMyDoctorReviews(String doctorUsername, Pageable pageable);

    /** Hồ sơ chi tiết bác sĩ kèm điểm đánh giá + 5 review gần nhất */
    DoctorDetailResponse getDoctorDetail(Long doctorId);

    /** Admin xem tất cả đánh giá */
    Page<ReviewResponse> findAll(Pageable pageable);

    /** Admin xóa đánh giá vi phạm */
    void deleteReview(Long id);
}
