package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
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
import ra.demo.service.ReviewService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepo;
    private final AppointmentRepository appointmentRepo;
    private final UserRepository userRepo;

    @Override
    @Transactional
    public ReviewResponse submitReview(ReviewRequest request, String patientUsername) {
        User patient = userRepo.findByUsername(patientUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        Appointment appointment = appointmentRepo.findById(request.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        // Chỉ được đánh giá lịch khám của chính mình
        if (appointment.getPatient() == null || !appointment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("Bạn chỉ được đánh giá lịch khám của chính mình");
        }

        // Lịch khám phải ở trạng thái COMPLETED
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new ApiException("Chỉ có thể đánh giá bác sĩ sau khi hoàn thành khám");
        }

        // Mỗi lịch khám chỉ đánh giá một lần
        if (reviewRepo.existsByAppointment(appointment)) {
            throw new ConflictException("Bạn đã đánh giá lịch khám này rồi");
        }

        Review review = reviewRepo.save(Review.builder()
                .patient(patient)
                .doctor(appointment.getDoctor())
                .appointment(appointment)
                .rating(request.getRating())
                .comment(request.getComment())
                .createdAt(LocalDateTime.now())
                .build());

        return ResponseMapper.toReview(review);
    }

    @Override
    public Page<ReviewResponse> getDoctorReviews(Long doctorId, Pageable pageable) {
        User doctor = userRepo.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ApiException("Người dùng này không phải bác sĩ");
        }

        return reviewRepo.findByDoctor(doctor, pageable)
                .map(ResponseMapper::toReview);
    }

    @Override
    public Page<ReviewResponse> getMyReviews(String patientUsername, Pageable pageable) {
        User patient = userRepo.findByUsername(patientUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        return reviewRepo.findByPatient(patient, pageable)
                .map(ResponseMapper::toReview);
    }

    @Override
    public DoctorDetailResponse getDoctorDetail(Long doctorId) {
        User doctor = userRepo.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ApiException("Người dùng này không phải bác sĩ");
        }

        Double avgRating = reviewRepo.averageRatingByDoctor(doctor);
        long totalReviews = reviewRepo.countByDoctor(doctor);

        // Lấy 5 review gần nhất
        List<ReviewResponse> recentReviews = reviewRepo
                .findByDoctor(doctor, PageRequest.of(0, 5, Sort.by("createdAt").descending()))
                .getContent()
                .stream()
                .map(ResponseMapper::toReview)
                .collect(Collectors.toList());

        return DoctorDetailResponse.builder()
                .id(doctor.getId())
                .username(doctor.getUsername())
                .fullName(doctor.getFullName())
                .email(doctor.getEmail())
                .phone(doctor.getPhone())
                .active(doctor.isActive())
                .averageRating(avgRating != null ? Math.round(avgRating * 10.0) / 10.0 : null)
                .totalReviews(totalReviews)
                .recentReviews(recentReviews)
                .build();
    }

    @Override
    public Page<ReviewResponse> findAll(Pageable pageable) {
        return reviewRepo.findAll(pageable).map(ResponseMapper::toReview);
    }

    @Override
    @Transactional
    public void deleteReview(Long id) {
        Review r = reviewRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá"));
        reviewRepo.delete(r);
    }

    @Override
    public Page<ReviewResponse> getMyDoctorReviews(String doctorUsername, Pageable pageable) {
        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ApiException("Người dùng này không phải bác sĩ");
        }

        return reviewRepo.findByDoctor(doctor, pageable)
                .map(ResponseMapper::toReview);
    }
}
