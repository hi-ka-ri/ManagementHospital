package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import ra.demo.model.dto.response.AdminDashboardStatsResponse;
import ra.demo.model.dto.response.MonthlyAppointmentResponse;
import ra.demo.model.dto.response.TopDoctorResponse;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.ReviewRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.AdminDashboardService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private final AppointmentRepository appointmentRepo;
    private final UserRepository userRepo;
    private final MedicalRecordRepository medicalRecordRepo;
    private final ReviewRepository reviewRepo;

    @Override
    public AdminDashboardStatsResponse getOverallStats() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);

        return AdminDashboardStatsResponse.builder()
                // Users
                .totalUsers(userRepo.count())
                .totalAdmins(userRepo.countByRole(RoleName.ADMIN))
                .totalDoctors(userRepo.countByRole(RoleName.DOCTOR))
                .totalPatients(userRepo.countByRole(RoleName.PATIENT))
                .activeUsers(userRepo.countByActiveTrue())
                .inactiveUsers(userRepo.count() - userRepo.countByActiveTrue())
                // Appointments
                .totalAppointments(appointmentRepo.count())
                .todayAppointments(appointmentRepo.countByAppointmentTimeBetween(startOfDay, endOfDay))
                .pendingAppointments(appointmentRepo.countByStatus(AppointmentStatus.PENDING))
                .approvedAppointments(appointmentRepo.countByStatus(AppointmentStatus.APPROVED))
                .completedAppointments(appointmentRepo.countByStatus(AppointmentStatus.COMPLETED))
                .cancelledAppointments(appointmentRepo.countByStatus(AppointmentStatus.CANCELLED))
                // Records
                .totalMedicalRecords(medicalRecordRepo.count())
                // Reviews
                .totalReviews(reviewRepo.count())
                .build();
    }

    @Override
    public Map<String, Long> getAppointmentsByStatus() {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("PENDING", appointmentRepo.countByStatus(AppointmentStatus.PENDING));
        result.put("APPROVED", appointmentRepo.countByStatus(AppointmentStatus.APPROVED));
        result.put("REJECTED", appointmentRepo.countByStatus(AppointmentStatus.REJECTED));
        result.put("CANCELLED", appointmentRepo.countByStatus(AppointmentStatus.CANCELLED));
        result.put("COMPLETED", appointmentRepo.countByStatus(AppointmentStatus.COMPLETED));
        return result;
    }

    @Override
    public List<MonthlyAppointmentResponse> getAppointmentsByMonth(int year) {
        List<Object[]> raw = appointmentRepo.countByMonthInYear(year);

        // Khởi tạo đủ 12 tháng với count = 0
        Map<Integer, Long> monthMap = new LinkedHashMap<>();
        for (int m = 1; m <= 12; m++)
            monthMap.put(m, 0L);

        // Điền kết quả thực tế từ DB
        for (Object[] row : raw) {
            int month = ((Number) row[0]).intValue();
            long count = ((Number) row[1]).longValue();
            monthMap.put(month, count);
        }

        String[] monthNames = { "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
                "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
                "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12" };

        List<MonthlyAppointmentResponse> result = new ArrayList<>();
        monthMap.forEach((month, count) -> result.add(MonthlyAppointmentResponse.builder()
                .month(month)
                .monthName(monthNames[month - 1])
                .count(count)
                .build()));
        return result;
    }

    @Override
    public List<TopDoctorResponse> getTopDoctors(int limit) {
        List<Object[]> raw = appointmentRepo.findTopDoctors((Pageable) PageRequest.of(0, limit)).getContent();

        List<TopDoctorResponse> result = new ArrayList<>();
        for (Object[] row : raw) {
            User doctor = (User) row[0];
            long cnt = ((Number) row[1]).longValue();
            result.add(TopDoctorResponse.builder()
                    .doctorId(doctor.getId())
                    .doctorName(doctor.getFullName())
                    .email(doctor.getEmail())
                    .phone(doctor.getPhone())
                    .appointmentCount(cnt)
                    .build());
        }
        return result;
    }

    @Override
    public Map<String, Long> getUsersByRole() {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("ADMIN", userRepo.countByRole(RoleName.ADMIN));
        result.put("DOCTOR", userRepo.countByRole(RoleName.DOCTOR));
        result.put("PATIENT", userRepo.countByRole(RoleName.PATIENT));
        return result;
    }
}
