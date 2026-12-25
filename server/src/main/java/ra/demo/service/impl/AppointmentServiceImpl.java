package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.AppointmentRequest;
import ra.demo.model.dto.request.AppointmentStatusRequest;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.DoctorDashboardResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.AppointmentService;
import ra.demo.service.DoctorScheduleService;
import ra.demo.service.NotificationService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

    /** Trạng thái đang chiếm giữ khung giờ (dùng để chặn trùng lịch) */
    public static final List<AppointmentStatus> ACTIVE_BOOKING_STATUSES = List.of(
            AppointmentStatus.PENDING,
            AppointmentStatus.APPROVED,
            AppointmentStatus.PENDING_PAYMENT,
            AppointmentStatus.PENDING_COUNTER,
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.IN_EXAMINATION);

    private final AppointmentRepository repo;
    private final UserRepository userRepo;
    private final MedicalRecordRepository medicalRecordRepo;
    private final DoctorScheduleService doctorScheduleService;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public AppointmentResponse create(AppointmentRequest r, String username) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        User doctor = userRepo.findById(r.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ApiException("Người dùng được chọn không phải là bác sĩ");
        }

        if (!doctor.isActive()) {
            throw new ApiException("Bác sĩ hiện không hoạt động");
        }

        if (doctorScheduleService != null
                && !doctorScheduleService.isSlotAllowedByDoctorSchedule(doctor.getId(), r.getAppointmentTime())) {
            throw new ApiException("Khung giờ này không nằm trong ca làm việc khả dụng hoặc bác sĩ đang nghỉ phép");
        }

        // Acquire pessimistic locks in deterministic ascending user ID order to prevent double-booking & deadlocks
        if (patient.getId() != null && doctor.getId() != null) {
            Long firstId = Math.min(patient.getId(), doctor.getId());
            Long secondId = Math.max(patient.getId(), doctor.getId());
            userRepo.findByIdForUpdate(firstId);
            if (!secondId.equals(firstId)) {
                userRepo.findByIdForUpdate(secondId);
            }
        }

        if (repo.existsByDoctorAndAppointmentTimeAndStatusIn(
                doctor,
                r.getAppointmentTime(),
                ACTIVE_BOOKING_STATUSES)) {
            throw new ConflictException("Bác sĩ đã có lịch khám vào thời gian này");
        }

        if (repo.existsByPatientAndAppointmentTimeAndStatusIn(
                patient,
                r.getAppointmentTime(),
                ACTIVE_BOOKING_STATUSES)) {
            throw new ConflictException("Bạn đã có lịch khám khác vào thời gian này");
        }

        Appointment a = repo.save(
                Appointment.builder()
                        .patient(patient)
                        .doctor(doctor)
                        .appointmentTime(r.getAppointmentTime())
                        .symptomDescription(r.getSymptomDescription())
                        .status(AppointmentStatus.PENDING)
                        .build()
        );

        return ResponseMapper.toAppointment(a);
    }

    @Override
    public Page<AppointmentResponse> patientHistory(String username, Pageable p) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        return repo.findByPatient(patient, p)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    public Page<AppointmentResponse> doctorAppointments(String username, Pageable p) {
        User doctor = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        return repo.findByDoctor(doctor, p)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    @Transactional
    public AppointmentResponse updateStatus(Long id, AppointmentStatusRequest r) {
        Appointment a = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        validateTransition(a.getStatus(), r.getStatus());

        a.setStatus(r.getStatus());
        Appointment saved = repo.save(a);
        if (notificationService != null) {
            notificationService.notifyAppointmentStatusChange(saved);
        }
        return ResponseMapper.toAppointment(saved);
    }

    @Override
    @Transactional
    public AppointmentResponse updateStatusByDoctor(Long id, AppointmentStatusRequest r, String doctorUsername) {
        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        Appointment a = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        if (!a.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Bác sĩ chỉ được cập nhật lịch khám của chính mình");
        }

        validateTransition(a.getStatus(), r.getStatus());

        a.setStatus(r.getStatus());
        Appointment saved = repo.save(a);
        if (notificationService != null) {
            notificationService.notifyAppointmentStatusChange(saved);
        }
        return ResponseMapper.toAppointment(saved);
    }

    @Override
    public Page<AppointmentResponse> findAll(Pageable pageable) {
        return repo.findAll(pageable)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    @Transactional
    public AppointmentResponse cancelByPatient(Long id, String patientUsername) {
        User patient = userRepo.findByUsername(patientUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        Appointment a = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        if (a.getPatient() == null || !a.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("Bệnh nhân chỉ được hủy lịch khám của chính mình");
        }

        if (a.getStatus() != AppointmentStatus.PENDING && a.getStatus() != AppointmentStatus.APPROVED) {
            throw new ApiException("Chỉ có thể hủy lịch đang chờ duyệt hoặc đã duyệt");
        }

        a.setStatus(AppointmentStatus.CANCELLED);
        return ResponseMapper.toAppointment(repo.save(a));
    }

    // ===== ADMIN - Mới =====

    @Override
    public Page<AppointmentResponse> findToday(Pageable pageable) {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);
        return repo.findByAppointmentTimeBetween(startOfDay, endOfDay, pageable)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    public Page<AppointmentResponse> filterAppointments(AppointmentStatus status, Long doctorId, Long patientId,
                                                        LocalDateTime from, LocalDateTime to, Pageable pageable) {
        return repo.filterAppointments(status, doctorId, patientId, from, to, pageable)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    @Transactional
    public void deleteAppointment(Long id) {
        Appointment a = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
        repo.delete(a);
    }

    // ===== DOCTOR - Mới =====

    @Override
    public Page<AppointmentResponse> doctorAppointmentsToday(String username, Pageable pageable) {
        User doctor = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);

        return repo.findByDoctorAndAppointmentTimeBetween(doctor, startOfDay, endOfDay, pageable)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    public Page<AppointmentResponse> doctorFilterAppointments(String username, AppointmentStatus status,
                                                              LocalDateTime from, LocalDateTime to, Pageable pageable) {
        User doctor = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        return repo.filterAppointments(status, doctor.getId(), null, from, to, pageable)
                .map(ResponseMapper::toAppointment);
    }

    @Override
    public AppointmentResponse findById(Long id) {
        return ResponseMapper.toAppointment(
                repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám")));
    }

    // ===== PATIENT - Mới =====

    @Override
    public AppointmentResponse findByIdForPatient(Long id, String username) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        Appointment a = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        if (a.getPatient() == null || !a.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("Bạn không có quyền xem lịch khám này");
        }

        return ResponseMapper.toAppointment(a);
    }

    @Override
    public Page<AppointmentResponse> patientUpcomingAppointments(String username, Pageable pageable) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        return repo.findByPatientAndAppointmentTimeAfterAndStatusIn(
                        patient,
                        LocalDateTime.now(),
                        ACTIVE_BOOKING_STATUSES,
                        pageable)
                .map(ResponseMapper::toAppointment);
    }

    // ===== DOCTOR DASHBOARD =====

    @Override
    public DoctorDashboardResponse getDoctorDashboard(String username) {
        User doctor = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);

        long total = repo.countByDoctor(doctor);
        long today = repo.countByDoctorAndAppointmentTimeBetween(doctor, startOfDay, endOfDay);
        long pending = repo.countByDoctorAndStatus(doctor, AppointmentStatus.PENDING);
        long completed = repo.countByDoctorAndStatus(doctor, AppointmentStatus.COMPLETED);
        long records = medicalRecordRepo.countByDoctor(doctor);

        return DoctorDashboardResponse.builder()
                .totalAppointments(total)
                .todayAppointments(today)
                .pendingAppointments(pending)
                .completedAppointments(completed)
                .totalRecords(records)
                .build();
    }

    // ===== DOCTOR PATIENTS =====

    @Override
    public List<UserResponse> getMyPatients(String doctorUsername) {
        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        return repo.findDistinctPatientsByDoctor(doctor)
                .stream()
                .map(ResponseMapper::toUser)
                .collect(Collectors.toList());
    }

    private void validateTransition(AppointmentStatus current, AppointmentStatus next) {
        if (current == next) {
            return;
        }

        boolean ok =
                (current == AppointmentStatus.PENDING
                        && (next == AppointmentStatus.APPROVED
                        || next == AppointmentStatus.REJECTED
                        || next == AppointmentStatus.CANCELLED))
                        ||
                        (current == AppointmentStatus.APPROVED
                                && (next == AppointmentStatus.COMPLETED
                                || next == AppointmentStatus.CANCELLED))
                        ||
                        (current == AppointmentStatus.CONFIRMED
                                && (next == AppointmentStatus.IN_EXAMINATION
                                || next == AppointmentStatus.COMPLETED
                                || next == AppointmentStatus.CANCELLED))
                        ||
                        (current == AppointmentStatus.IN_EXAMINATION
                                && next == AppointmentStatus.COMPLETED);

        if (!ok) {
            throw new ApiException(
                    "Không thể chuyển trạng thái lịch khám từ "
                            + current
                            + " sang "
                            + next
            );
        }
    }
}
