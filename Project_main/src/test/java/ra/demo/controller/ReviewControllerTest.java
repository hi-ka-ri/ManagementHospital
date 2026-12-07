package ra.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.ReviewResponse;
import ra.demo.service.ReviewService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReviewControllerTest {

    private final ReviewService service = mock(ReviewService.class);
    private final ReviewController controller = new ReviewController(service);

    // ─── Admin: get all reviews ───────────────────────────────────────────────

    @Test
    void adminAll_shouldReturn200WithReviewPage() {
        ReviewResponse review = ReviewResponse.builder()
                .id(1L).rating(5).comment("Tốt lắm!")
                .patientName("Nguyen Van A").doctorName("BS. Tran B").build();

        when(service.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review)));

        ResponseEntity<ApiDataResponse<org.springframework.data.domain.Page<ReviewResponse>>> response =
                controller.adminAll(0, 10);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, response.getBody().getData().getTotalElements());
    }

    // ─── Admin: delete review ─────────────────────────────────────────────────

    @Test
    void adminDelete_shouldReturn200AndCallService() {
        doNothing().when(service).deleteReview(1L);

        ResponseEntity<ApiDataResponse<Void>> response = controller.adminDelete(1L);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        verify(service).deleteReview(1L);
    }

    // ─── Public: doctor reviews ───────────────────────────────────────────────

    @Test
    void doctorReviews_shouldReturn200WithReviews() {
        when(service.getDoctorReviews(eq(2L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        ResponseEntity<ApiDataResponse<org.springframework.data.domain.Page<ReviewResponse>>> response =
                controller.doctorReviews(2L, 0, 10);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody().getData());
    }

    // ─── Public: doctor profile ───────────────────────────────────────────────

    @Test
    void doctorProfile_shouldReturn200WithDetail() {
        ra.demo.model.dto.response.DoctorDetailResponse detail =
                ra.demo.model.dto.response.DoctorDetailResponse.builder()
                        .id(2L).fullName("BS. Nguyen A").averageRating(4.8).totalReviews(10L)
                        .recentReviews(List.of()).build();

        when(service.getDoctorDetail(2L)).thenReturn(detail);

        ResponseEntity<ApiDataResponse<ra.demo.model.dto.response.DoctorDetailResponse>> response =
                controller.doctorProfile(2L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(4.8, response.getBody().getData().getAverageRating());
        assertEquals(10L, response.getBody().getData().getTotalReviews());
    }
}
