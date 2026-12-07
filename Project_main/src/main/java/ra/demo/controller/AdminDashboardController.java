package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.AdminDashboardStatsResponse;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.MonthlyAppointmentResponse;
import ra.demo.model.dto.response.TopDoctorResponse;
import ra.demo.service.AdminDashboardService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    /**
     * Thống kê tổng quan toàn hệ thống:
     * - Số lượng từng role user
     * - Tổng lịch khám, lịch hôm nay, theo trạng thái
     * - Tổng bệnh án
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiDataResponse<AdminDashboardStatsResponse>> stats() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Get dashboard stats successfully",
                dashboardService.getOverallStats(), 200));
    }

    /**
     * Số lượng lịch khám theo từng trạng thái
     * Response: { "PENDING": 5, "APPROVED": 3, "COMPLETED": 10, ... }
     */
    @GetMapping("/appointments-by-status")
    public ResponseEntity<ApiDataResponse<Map<String, Long>>> byStatus() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Get appointments by status successfully",
                dashboardService.getAppointmentsByStatus(), 200));
    }

    /**
     * Số lượng lịch khám theo từng tháng trong năm
     * Mặc định là năm hiện tại, có thể truyền ?year=2025
     * Response: [{ "month": 1, "monthName": "Tháng 1", "count": 15 }, ...]
     */
    @GetMapping("/appointments-by-month")
    public ResponseEntity<ApiDataResponse<List<MonthlyAppointmentResponse>>> byMonth(
            @RequestParam(defaultValue = "0") int year) {
        int targetYear = year == 0 ? LocalDate.now().getYear() : year;
        return ResponseEntity.ok(ApiDataResponse.success(
                "Get appointments by month successfully",
                dashboardService.getAppointmentsByMonth(targetYear), 200));
    }

    /**
     * Top bác sĩ có nhiều lịch khám nhất
     * Mặc định top 5, có thể truyền ?limit=10
     */
    @GetMapping("/top-doctors")
    public ResponseEntity<ApiDataResponse<List<TopDoctorResponse>>> topDoctors(
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Get top doctors successfully",
                dashboardService.getTopDoctors(limit), 200));
    }

    /**
     * Số lượng user theo từng role
     * Response: { "ADMIN": 3, "DOCTOR": 5, "PATIENT": 20 }
     */
    @GetMapping("/users-by-role")
    public ResponseEntity<ApiDataResponse<Map<String, Long>>> usersByRole() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Get users by role successfully",
                dashboardService.getUsersByRole(), 200));
    }
}
