package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.ReviewRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.DoctorDetailResponse;
import ra.demo.model.dto.response.ReviewResponse;
import ra.demo.service.ReviewService;

/**
 * ReviewController — expose toàn bộ chức năng đánh giá bác sĩ.
 *
 * PATIENT:
 *   POST   /api/v1/patient/reviews              — Gửi đánh giá sau lịch khám COMPLETED
 *   GET    /api/v1/patient/reviews               — Xem danh sách đánh giá của bản thân
 *
 * DOCTOR:
 *   GET    /api/v1/doctor/reviews                — Xem tất cả đánh giá mà bệnh nhân gửi cho mình
 *
 * PUBLIC (authenticated):
 *   GET    /api/v1/reviews/doctors/{id}          — Xem đánh giá của một bác sĩ
 *   GET    /api/v1/reviews/doctors/{id}/profile  — Hồ sơ chi tiết bác sĩ kèm rating + 5 review gần nhất
 *
 * ADMIN:
 *   GET    /api/v1/admin/reviews                 — Xem tất cả đánh giá (phân trang)
 *   DELETE /api/v1/admin/reviews/{id}            — Xóa đánh giá vi phạm
 */
@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    // ─────────────────── PATIENT ───────────────────

    /** Bệnh nhân gửi đánh giá sau lịch khám COMPLETED */
    @PostMapping("/api/v1/patient/reviews")
    public ResponseEntity<ApiDataResponse<ReviewResponse>> submit(
            @Valid @RequestBody ReviewRequest r, Authentication a) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiDataResponse.success("Gửi đánh giá thành công",
                        reviewService.submitReview(r, a.getName()), 201));
    }

    /** Bệnh nhân xem tất cả đánh giá của mình */
    @GetMapping("/api/v1/patient/reviews")
    public ResponseEntity<ApiDataResponse<Page<ReviewResponse>>> myReviews(
            Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy đánh giá của bạn thành công",
                reviewService.getMyReviews(a.getName(),
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    // ─────────────────── DOCTOR ───────────────────

    /** Bác sĩ xem tất cả đánh giá mà bệnh nhân gửi cho mình */
    @GetMapping("/api/v1/doctor/reviews")
    public ResponseEntity<ApiDataResponse<Page<ReviewResponse>>> myDoctorReviews(
            Authentication a,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // Tái sử dụng getDoctorReviews bằng cách lấy doctorId từ username
        // Sử dụng getMyReviews theo chiều doctor thông qua DoctorDetailResponse
        // → dùng endpoint getDoctorReviewsByUsername trực tiếp
        return ResponseEntity.ok(ApiDataResponse.success("Lấy đánh giá của bạn thành công",
                reviewService.getMyDoctorReviews(a.getName(),
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    // ─────────────────── PUBLIC (authenticated) ───────────────────

    /** Xem tất cả đánh giá của một bác sĩ theo doctorId */
    @GetMapping("/api/v1/reviews/doctors/{doctorId}")
    public ResponseEntity<ApiDataResponse<Page<ReviewResponse>>> doctorReviews(
            @PathVariable Long doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy đánh giá bác sĩ thành công",
                reviewService.getDoctorReviews(doctorId,
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Hồ sơ chi tiết bác sĩ: thông tin + điểm TB + 5 review gần nhất */
    @GetMapping("/api/v1/reviews/doctors/{doctorId}/profile")
    public ResponseEntity<ApiDataResponse<DoctorDetailResponse>> doctorProfile(
            @PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy hồ sơ bác sĩ thành công",
                reviewService.getDoctorDetail(doctorId), 200));
    }

    // ─────────────────── ADMIN ───────────────────

    /** Admin xem tất cả đánh giá (phân trang, mới nhất trước) */
    @GetMapping("/api/v1/admin/reviews")
    public ResponseEntity<ApiDataResponse<Page<ReviewResponse>>> adminAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Lấy tất cả đánh giá thành công",
                reviewService.findAll(
                        PageRequest.of(page, size, Sort.by("createdAt").descending())), 200));
    }

    /** Admin xóa đánh giá vi phạm */
    @DeleteMapping("/api/v1/admin/reviews/{id}")
    public ResponseEntity<ApiDataResponse<Void>> adminDelete(@PathVariable Long id) {
        reviewService.deleteReview(id);
        return ResponseEntity.ok(ApiDataResponse.success("Xóa đánh giá thành công", null, 200));
    }
}
