package ra.demo.service;

import ra.demo.model.dto.response.AdminDashboardStatsResponse;
import ra.demo.model.dto.response.MonthlyAppointmentResponse;
import ra.demo.model.dto.response.TopDoctorResponse;

import java.util.List;
import java.util.Map;

public interface AdminDashboardService {
    /** Thống kê tổng quan toàn hệ thống */
    AdminDashboardStatsResponse getOverallStats();

    /** Số lượng lịch khám theo từng trạng thái */
    Map<String, Long> getAppointmentsByStatus();

    /** Số lượng lịch khám theo từng tháng trong năm */
    List<MonthlyAppointmentResponse> getAppointmentsByMonth(int year);

    /** Top N bác sĩ có nhiều lịch khám nhất */
    List<TopDoctorResponse> getTopDoctors(int limit);

    /** Số lượng user theo từng role */
    Map<String, Long> getUsersByRole();
}
