package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorDashboardResponse {
    private long totalAppointments;
    private long todayAppointments;
    private long pendingAppointments;
    private long completedAppointments;
    private long totalRecords;
}
