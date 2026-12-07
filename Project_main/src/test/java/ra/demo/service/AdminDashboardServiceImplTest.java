package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import ra.demo.service.impl.AdminDashboardServiceImpl;

import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceImplTest {

    @Mock AppointmentRepository appointmentRepo;
    @Mock UserRepository userRepo;
    @Mock MedicalRecordRepository medicalRecordRepo;
    @Mock ReviewRepository reviewRepo;
    @InjectMocks AdminDashboardServiceImpl service;

    // ─── getOverallStats ──────────────────────────────────────────────────────

    @Test
    void getOverallStats_shouldReturnCorrectCounts() {
        when(userRepo.count()).thenReturn(10L);
        when(userRepo.countByRole(RoleName.ADMIN)).thenReturn(2L);
        when(userRepo.countByRole(RoleName.DOCTOR)).thenReturn(3L);
        when(userRepo.countByRole(RoleName.PATIENT)).thenReturn(5L);
        when(userRepo.countByActiveTrue()).thenReturn(8L);
        when(appointmentRepo.count()).thenReturn(50L);
        when(appointmentRepo.countByAppointmentTimeBetween(any(), any())).thenReturn(5L);
        when(appointmentRepo.countByStatus(AppointmentStatus.PENDING)).thenReturn(10L);
        when(appointmentRepo.countByStatus(AppointmentStatus.APPROVED)).thenReturn(15L);
        when(appointmentRepo.countByStatus(AppointmentStatus.COMPLETED)).thenReturn(20L);
        when(appointmentRepo.countByStatus(AppointmentStatus.CANCELLED)).thenReturn(5L);
        when(medicalRecordRepo.count()).thenReturn(30L);
        when(reviewRepo.count()).thenReturn(12L);

        AdminDashboardStatsResponse stats = service.getOverallStats();

        assertNotNull(stats);
        assertEquals(10L, stats.getTotalUsers());
        assertEquals(2L, stats.getTotalAdmins());
        assertEquals(3L, stats.getTotalDoctors());
        assertEquals(5L, stats.getTotalPatients());
        assertEquals(8L, stats.getActiveUsers());
        assertEquals(2L, stats.getInactiveUsers()); // 10 - 8
        assertEquals(50L, stats.getTotalAppointments());
        assertEquals(5L, stats.getTodayAppointments());
        assertEquals(10L, stats.getPendingAppointments());
        assertEquals(15L, stats.getApprovedAppointments());
        assertEquals(20L, stats.getCompletedAppointments());
        assertEquals(5L, stats.getCancelledAppointments());
        assertEquals(30L, stats.getTotalMedicalRecords());
        assertEquals(12L, stats.getTotalReviews());
    }

    @Test
    void getOverallStats_shouldCalculateInactiveCorrectly_whenAllActive() {
        when(userRepo.count()).thenReturn(5L);
        when(userRepo.countByRole(any())).thenReturn(0L);
        when(userRepo.countByActiveTrue()).thenReturn(5L); // all active
        when(appointmentRepo.count()).thenReturn(0L);
        when(appointmentRepo.countByAppointmentTimeBetween(any(), any())).thenReturn(0L);
        when(appointmentRepo.countByStatus(any())).thenReturn(0L);
        when(medicalRecordRepo.count()).thenReturn(0L);
        when(reviewRepo.count()).thenReturn(0L);

        AdminDashboardStatsResponse stats = service.getOverallStats();

        assertEquals(0L, stats.getInactiveUsers()); // 5 - 5 = 0
    }

    // ─── getAppointmentsByStatus ───────────────────────────────────────────────

    @Test
    void getAppointmentsByStatus_shouldReturnAllStatuses() {
        when(appointmentRepo.countByStatus(AppointmentStatus.PENDING)).thenReturn(3L);
        when(appointmentRepo.countByStatus(AppointmentStatus.APPROVED)).thenReturn(7L);
        when(appointmentRepo.countByStatus(AppointmentStatus.REJECTED)).thenReturn(1L);
        when(appointmentRepo.countByStatus(AppointmentStatus.CANCELLED)).thenReturn(2L);
        when(appointmentRepo.countByStatus(AppointmentStatus.COMPLETED)).thenReturn(15L);

        Map<String, Long> result = service.getAppointmentsByStatus();

        assertNotNull(result);
        assertEquals(5, result.size());
        assertEquals(3L, result.get("PENDING"));
        assertEquals(7L, result.get("APPROVED"));
        assertEquals(1L, result.get("REJECTED"));
        assertEquals(2L, result.get("CANCELLED"));
        assertEquals(15L, result.get("COMPLETED"));
    }

    // ─── getAppointmentsByMonth ────────────────────────────────────────────────

    @Test
    void getAppointmentsByMonth_shouldReturn12Months() {
        // DB chỉ trả về tháng 7 có dữ liệu
        Object[] row = new Object[]{7, 25L};
        when(appointmentRepo.countByMonthInYear(2026)).thenReturn(List.<Object[]>of(row));

        List<MonthlyAppointmentResponse> result = service.getAppointmentsByMonth(2026);

        assertEquals(12, result.size());

        MonthlyAppointmentResponse jan = result.get(0);
        assertEquals(1, jan.getMonth());
        assertEquals("Tháng 1", jan.getMonthName());
        assertEquals(0L, jan.getCount());

        MonthlyAppointmentResponse jul = result.get(6);
        assertEquals(7, jul.getMonth());
        assertEquals("Tháng 7", jul.getMonthName());
        assertEquals(25L, jul.getCount());
    }

    @Test
    void getAppointmentsByMonth_shouldReturnAllZeros_whenNoData() {
        when(appointmentRepo.countByMonthInYear(2025)).thenReturn(List.of());

        List<MonthlyAppointmentResponse> result = service.getAppointmentsByMonth(2025);

        assertEquals(12, result.size());
        assertTrue(result.stream().allMatch(m -> m.getCount() == 0L));
    }

    // ─── getTopDoctors ────────────────────────────────────────────────────────

    @Test
    void getTopDoctors_shouldReturnDoctorList() {
        User doctor = User.builder().id(2L).username("doctor").email("d@h.com")
                .fullName("BS. Nguyen A").phone("0900").password("x")
                .role(RoleName.DOCTOR).active(true).build();
        Object[] row = new Object[]{doctor, 20L};

        when(appointmentRepo.findTopDoctors(any())).thenReturn(new PageImpl<>(List.<Object[]>of(row)));

        List<TopDoctorResponse> result = service.getTopDoctors(5);

        assertEquals(1, result.size());
        assertEquals(2L, result.get(0).getDoctorId());
        assertEquals("BS. Nguyen A", result.get(0).getDoctorName());
        assertEquals(20L, result.get(0).getAppointmentCount());
    }

    @Test
    void getTopDoctors_shouldReturnEmpty_whenNoAppointments() {
        when(appointmentRepo.findTopDoctors(any())).thenReturn(new PageImpl<>(List.of()));

        List<TopDoctorResponse> result = service.getTopDoctors(5);

        assertTrue(result.isEmpty());
    }

    // ─── getUsersByRole ───────────────────────────────────────────────────────

    @Test
    void getUsersByRole_shouldReturnAllRoles() {
        when(userRepo.countByRole(RoleName.ADMIN)).thenReturn(2L);
        when(userRepo.countByRole(RoleName.DOCTOR)).thenReturn(5L);
        when(userRepo.countByRole(RoleName.PATIENT)).thenReturn(30L);

        Map<String, Long> result = service.getUsersByRole();

        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals(2L, result.get("ADMIN"));
        assertEquals(5L, result.get("DOCTOR"));
        assertEquals(30L, result.get("PATIENT"));
    }
}
