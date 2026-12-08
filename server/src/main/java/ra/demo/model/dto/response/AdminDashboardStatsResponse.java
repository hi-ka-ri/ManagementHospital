package ra.demo.model.dto.response;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminDashboardStatsResponse {
    // User stats
    private long totalUsers;
    private long totalAdmins;
    private long totalDoctors;
    private long totalPatients;
    private long activeUsers;
    private long inactiveUsers;

    // Appointment stats
    private long totalAppointments;
    private long todayAppointments;
    private long pendingAppointments;
    private long approvedAppointments;
    private long completedAppointments;
    private long cancelledAppointments;

    // Medical record stats
    private long totalMedicalRecords;

    // Review stats
    private long totalReviews;
}
