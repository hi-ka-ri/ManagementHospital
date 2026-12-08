package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.ReviewRequest;
import ra.demo.model.dto.response.DoctorDetailResponse;
import ra.demo.model.dto.response.ReviewResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.Review;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.ReviewRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.impl.ReviewServiceImpl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock ReviewRepository reviewRepo;
    @Mock AppointmentRepository appointmentRepo;
    @Mock UserRepository userRepo;
    @InjectMocks ReviewServiceImpl service;

    // ─── Helpers ───────────────────────────────────────────────────────────────

    private User patient() {
        return User.builder().id(1L).username("patient").email("p@h.com")
                .fullName("Patient One").password("x").role(RoleName.PATIENT).active(true).build();
    }

    private User doctor() {
        return User.builder().id(2L).username("doctor").email("d@h.com")
                .fullName("BS. Nguyen A").password("x").role(RoleName.DOCTOR).active(true).build();
    }

    private Appointment completedAppointment(User patient, User doctor) {
        return Appointment.builder()
                .id(10L).patient(patient).doctor(doctor)
                .appointmentTime(LocalDateTime.now().minusDays(1))
                .status(AppointmentStatus.COMPLETED)
                .symptomDescription("Đau đầu").build();
    }

    // ─── submitReview ──────────────────────────────────────────────────────────

    @Test
    void submitReview_shouldSucceed_whenAppointmentCompletedAndNotReviewed() {
        User patient = patient();
        User doctor = doctor();
        Appointment appointment = completedAppointment(patient, doctor);

        ReviewRequest request = new ReviewRequest();
        request.setAppointmentId(10L);
        request.setRating(5);
        request.setComment("Rất tốt!");

        Review savedReview = Review.builder()
                .id(1L).patient(patient).doctor(doctor).appointment(appointment)
                .rating(5).comment("Rất tốt!").createdAt(LocalDateTime.now()).build();

        when(userRepo.findByUsername("patient")).thenReturn(Optional.of(patient));
        when(appointmentRepo.findById(10L)).thenReturn(Optional.of(appointment));
        when(reviewRepo.existsByAppointment(appointment)).thenReturn(false);
        when(reviewRepo.save(any(Review.class))).thenReturn(savedReview);

        ReviewResponse response = service.submitReview(request, "patient");

        assertNotNull(response);
        assertEquals(5, response.getRating());
        assertEquals("Rất tốt!", response.getComment());
        verify(reviewRepo).save(any(Review.class));
    }

    @Test
    void submitReview_shouldThrow_whenAppointmentNotCompleted() {
        User patient = patient();
        User doctor = doctor();
        Appointment appointment = Appointment.builder()
                .id(10L).patient(patient).doctor(doctor)
                .appointmentTime(LocalDateTime.now().plusDays(1))
                .status(AppointmentStatus.PENDING)
                .build();

        ReviewRequest request = new ReviewRequest();
        request.setAppointmentId(10L);
        request.setRating(4);
        request.setComment("Oke");

        when(userRepo.findByUsername("patient")).thenReturn(Optional.of(patient));
        when(appointmentRepo.findById(10L)).thenReturn(Optional.of(appointment));

        assertThrows(ApiException.class, () -> service.submitReview(request, "patient"));
        verify(reviewRepo, never()).save(any());
    }

    @Test
    void submitReview_shouldThrow_whenAlreadyReviewed() {
        User patient = patient();
        User doctor = doctor();
        Appointment appointment = completedAppointment(patient, doctor);

        ReviewRequest request = new ReviewRequest();
        request.setAppointmentId(10L);
        request.setRating(3);
        request.setComment("Oke");

        when(userRepo.findByUsername("patient")).thenReturn(Optional.of(patient));
        when(appointmentRepo.findById(10L)).thenReturn(Optional.of(appointment));
        when(reviewRepo.existsByAppointment(appointment)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.submitReview(request, "patient"));
        verify(reviewRepo, never()).save(any());
    }

    @Test
    void submitReview_shouldThrow_whenPatientNotOwnerOfAppointment() {
        User patient = patient();
        User anotherPatient = User.builder().id(99L).username("other").email("other@h.com")
                .fullName("Other Patient").password("x").role(RoleName.PATIENT).active(true).build();
        User doctor = doctor();
        Appointment appointment = completedAppointment(anotherPatient, doctor); // belongs to anotherPatient

        ReviewRequest request = new ReviewRequest();
        request.setAppointmentId(10L);
        request.setRating(4);
        request.setComment("Test");

        when(userRepo.findByUsername("patient")).thenReturn(Optional.of(patient));
        when(appointmentRepo.findById(10L)).thenReturn(Optional.of(appointment));

        assertThrows(ForbiddenException.class, () -> service.submitReview(request, "patient"));
    }

    // ─── getDoctorReviews ──────────────────────────────────────────────────────

    @Test
    void getDoctorReviews_shouldReturnPage_whenDoctorExists() {
        User doctor = doctor();
        PageRequest pageable = PageRequest.of(0, 10);
        Review review = Review.builder().id(1L).patient(patient()).doctor(doctor)
                .appointment(completedAppointment(patient(), doctor))
                .rating(5).comment("Tốt lắm!").createdAt(LocalDateTime.now()).build();
        Page<Review> page = new PageImpl<>(List.of(review));

        when(userRepo.findById(2L)).thenReturn(Optional.of(doctor));
        when(reviewRepo.findByDoctor(doctor, pageable)).thenReturn(page);

        Page<ReviewResponse> result = service.getDoctorReviews(2L, pageable);

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void getDoctorReviews_shouldThrow_whenUserIsNotDoctor() {
        User patientAsDoctor = patient(); // role = PATIENT
        when(userRepo.findById(1L)).thenReturn(Optional.of(patientAsDoctor));

        assertThrows(ApiException.class, () ->
                service.getDoctorReviews(1L, PageRequest.of(0, 10)));
    }

    // ─── getMyDoctorReviews ────────────────────────────────────────────────────

    @Test
    void getMyDoctorReviews_shouldReturnReviews_forAuthenticatedDoctor() {
        User doctor = doctor();
        Page<Review> page = new PageImpl<>(List.of());
        PageRequest pageable = PageRequest.of(0, 10);

        when(userRepo.findByUsername("doctor")).thenReturn(Optional.of(doctor));
        when(reviewRepo.findByDoctor(doctor, pageable)).thenReturn(page);

        Page<ReviewResponse> result = service.getMyDoctorReviews("doctor", pageable);

        assertNotNull(result);
        assertEquals(0, result.getTotalElements());
    }

    // ─── getDoctorDetail ──────────────────────────────────────────────────────

    @Test
    void getDoctorDetail_shouldReturnProfile_withAverageRating() {
        User doctor = doctor();
        Page<Review> reviewPage = new PageImpl<>(List.of());

        when(userRepo.findById(2L)).thenReturn(Optional.of(doctor));
        when(reviewRepo.averageRatingByDoctor(doctor)).thenReturn(4.5);
        when(reviewRepo.countByDoctor(doctor)).thenReturn(10L);
        when(reviewRepo.findByDoctor(eq(doctor), any())).thenReturn(reviewPage);

        DoctorDetailResponse detail = service.getDoctorDetail(2L);

        assertNotNull(detail);
        assertEquals(2L, detail.getId());
        assertEquals(4.5, detail.getAverageRating());
        assertEquals(10L, detail.getTotalReviews());
    }

    @Test
    void getDoctorDetail_shouldHandleNoReviews_withNullRating() {
        User doctor = doctor();
        Page<Review> reviewPage = new PageImpl<>(List.of());

        when(userRepo.findById(2L)).thenReturn(Optional.of(doctor));
        when(reviewRepo.averageRatingByDoctor(doctor)).thenReturn(null); // no reviews
        when(reviewRepo.countByDoctor(doctor)).thenReturn(0L);
        when(reviewRepo.findByDoctor(eq(doctor), any())).thenReturn(reviewPage);

        DoctorDetailResponse detail = service.getDoctorDetail(2L);

        assertNull(detail.getAverageRating());
        assertEquals(0L, detail.getTotalReviews());
    }

    // ─── deleteReview ─────────────────────────────────────────────────────────

    @Test
    void deleteReview_shouldDeleteSuccessfully_whenExists() {
        User patient = patient();
        User doctor = doctor();
        Review review = Review.builder().id(1L).patient(patient).doctor(doctor)
                .appointment(completedAppointment(patient, doctor))
                .rating(4).comment("Good").createdAt(LocalDateTime.now()).build();

        when(reviewRepo.findById(1L)).thenReturn(Optional.of(review));

        assertDoesNotThrow(() -> service.deleteReview(1L));
        verify(reviewRepo).delete(review);
    }

    @Test
    void deleteReview_shouldThrow_whenNotFound() {
        when(reviewRepo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.deleteReview(999L));
        verify(reviewRepo, never()).delete(any());
    }
}
