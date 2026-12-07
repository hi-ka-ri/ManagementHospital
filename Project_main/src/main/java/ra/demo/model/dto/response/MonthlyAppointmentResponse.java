package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonthlyAppointmentResponse {
    private int month;       // 1-12
    private String monthName; // Tháng 1 - Tháng 12
    private long count;
}
