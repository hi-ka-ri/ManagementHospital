package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.response.AvailableSlotResponse;
import ra.demo.model.dto.response.ClinicInfoResponse;
import ra.demo.model.dto.response.PublicDoctorResponse;
import ra.demo.model.dto.response.SpecialtyResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.DoctorProfile;
import ra.demo.model.entity.Specialty;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.DoctorProfileRepository;
import ra.demo.repository.ReviewRepository;
import ra.demo.repository.SpecialtyRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.impl.AppointmentServiceImpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicClinicService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<LocalTime> CLINIC_30M_SLOTS = List.of(
            LocalTime.of(8, 0), LocalTime.of(8, 30),
            LocalTime.of(9, 0), LocalTime.of(9, 30),
            LocalTime.of(10, 0), LocalTime.of(10, 30),
            LocalTime.of(11, 0),
            LocalTime.of(13, 30), LocalTime.of(14, 0),
            LocalTime.of(14, 30), LocalTime.of(15, 0),
            LocalTime.of(15, 30), LocalTime.of(16, 0),
            LocalTime.of(16, 30)
    );

    private final SpecialtyRepository specialtyRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;
    private final DoctorScheduleService doctorScheduleService;

    @Transactional(readOnly = true)
    public ClinicInfoResponse getClinicInfo() {
        List<SpecialtyResponse> specialties = getActiveSpecialties();
        return ClinicInfoResponse.builder()
                .clinicName("Phòng khám Đa khoa MedCare+")
                .tagline("Chăm sóc sức khỏe chuẩn y khoa — Đặt lịch minh bạch, theo dõi hồ sơ trọn đời")
                .address("Số 128 Nguyễn Văn Cừ, Quận 5, TP. Hồ Chí Minh")
                .hotline("1900 6868 (Nhánh 1: Tiếp đón • Nhánh 2: Cấp cứu 24/7)")
                .email("cskh@medcareplus.vn")
                .workingHours("Thứ 2 – Chủ nhật: Sáng 08:00 – 11:30 | Chiều 13:30 – 17:00")
                .workflowSteps(List.of(
                        "Bước 1: Tham khảo chuyên khoa hoặc trò chuyện với Trợ lý AI phân luồng triệu chứng để chọn đúng khoa & phòng khám.",
                        "Bước 2: Chọn bác sĩ, khung giờ trống 30 phút và nhập đầy đủ thông tin hành chính bệnh nhân.",
                        "Bước 3: Thanh toán hóa đơn bằng QR chuyển khoản Online (giữ chỗ 15 phút) hoặc thanh toán Tiền mặt trực tiếp tại quầy lễ tân.",
                        "Bước 4: Nhận tài khoản Hồ sơ Bệnh nhân ngay khi hóa đơn được xác nhận ĐÃ THANH TOÁN để theo dõi sinh hiệu, đơn thuốc và nhận xét của bác sĩ."
                ))
                .specialties(specialties)
                .build();
    }

    @Transactional(readOnly = true)
    public List<SpecialtyResponse> getActiveSpecialties() {
        List<Specialty> specialties = specialtyRepository.findByActiveTrueOrderByNameAsc();
        List<DoctorProfile> allProfiles = doctorProfileRepository.findAllByUserActiveTrueOrderByUserFullNameAsc();
        Map<Long, List<PublicDoctorResponse>> doctorsBySpecialty = new HashMap<>();

        for (DoctorProfile profile : allProfiles) {
            if (profile.getSpecialty() == null) continue;
            doctorsBySpecialty
                    .computeIfAbsent(profile.getSpecialty().getId(), k -> new ArrayList<>())
                    .add(toPublicDoctor(profile));
        }

        return specialties.stream()
                .map(s -> SpecialtyResponse.builder()
                        .id(s.getId())
                        .code(s.getCode())
                        .name(s.getName())
                        .roomNumber(s.getRoomNumber())
                        .description(s.getDescription())
                        .commonSymptoms(s.getCommonSymptoms())
                        .consultationFee(s.getConsultationFee())
                        .doctors(doctorsBySpecialty.getOrDefault(s.getId(), List.of()))
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PublicDoctorResponse> getPublicDoctors(Long specialtyId) {
        List<DoctorProfile> profiles = specialtyId != null
                ? doctorProfileRepository.findBySpecialtyIdAndUserActiveTrueOrderByUserFullNameAsc(specialtyId)
                : doctorProfileRepository.findAllByUserActiveTrueOrderByUserFullNameAsc();

        if (!profiles.isEmpty()) {
            return profiles.stream().map(this::toPublicDoctor).collect(Collectors.toList());
        }

        if (specialtyId != null) {
            return List.of();
        }

        return userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR).stream()
                .map(u -> PublicDoctorResponse.builder()
                        .id(u.getId())
                        .fullName(u.getFullName())
                        .degree("Bác sĩ chuyên khoa")
                        .experienceYears(5)
                        .consultationFee(200000.0)
                        .averageRating(reviewRepository.averageRatingByDoctor(u))
                        .totalReviews(reviewRepository.countByDoctor(u))
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AvailableSlotResponse> getAvailableSlots(Long doctorId, LocalDate date) {
        if (date == null) {
            throw new ApiException("Vui lòng chọn ngày khám hợp lệ");
        }
        User doctor = userRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));
        if (doctor.getRole() != RoleName.DOCTOR || !doctor.isActive()) {
            throw new ApiException("Bác sĩ hiện không khả dụng");
        }

        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.atTime(23, 59, 59);

        List<Appointment> booked = appointmentRepository.findByDoctorIdAndAppointmentTimeBetweenAndStatusIn(
                doctorId, dayStart, dayEnd, AppointmentServiceImpl.ACTIVE_BOOKING_STATUSES
        );
        Set<LocalTime> occupiedTimes = booked.stream()
                .map(a -> a.getAppointmentTime().toLocalTime().withSecond(0).withNano(0))
                .collect(Collectors.toSet());

        LocalDateTime now = LocalDateTime.now();
        List<LocalTime> doctorShiftSlots = doctorScheduleService.generateShiftSlotsForDate(doctorId, date);
        List<AvailableSlotResponse> slots = new ArrayList<>();
        for (LocalTime slotTime : doctorShiftSlots) {
            LocalDateTime slotDateTime = LocalDateTime.of(date, slotTime);
            boolean available = slotDateTime.isAfter(now) && !occupiedTimes.contains(slotTime);
            slots.add(AvailableSlotResponse.builder()
                    .time(slotTime.format(HH_MM))
                    .dateTime(slotDateTime)
                    .available(available)
                    .build());
        }
        return slots;
    }

    public boolean isValidClinicSlot(LocalTime time) {
        if (time == null) return false;
        LocalTime normalized = time.withSecond(0).withNano(0);
        return CLINIC_30M_SLOTS.contains(normalized);
    }

    public boolean isValidSlotForDoctor(Long doctorId, LocalDateTime dateTime) {
        return doctorScheduleService.isSlotAllowedByDoctorSchedule(doctorId, dateTime);
    }

    private PublicDoctorResponse toPublicDoctor(DoctorProfile p) {
        User u = p.getUser();
        Specialty s = p.getSpecialty();
        Double avg = reviewRepository.averageRatingByDoctor(u);
        long count = reviewRepository.countByDoctor(u);
        return PublicDoctorResponse.builder()
                .id(u.getId())
                .fullName(u.getFullName())
                .degree(p.getDegree())
                .experienceYears(p.getExperienceYears())
                .bio(p.getBio())
                .specialtyId(s != null ? s.getId() : null)
                .specialtyCode(s != null ? s.getCode() : null)
                .specialtyName(s != null ? s.getName() : null)
                .roomNumber(p.resolveRoomNumber())
                .consultationFee(p.resolveConsultationFee())
                .averageRating(avg != null ? Math.round(avg * 10.0) / 10.0 : null)
                .totalReviews(count)
                .build();
    }
}
