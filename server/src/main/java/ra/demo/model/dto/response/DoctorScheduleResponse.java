package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorScheduleResponse {
    private Long id;
    private Long doctorId;
    private String doctorName;
    private int dayOfWeek;
    private String dayLabel;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean active;
}
