package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorLeaveResponse {
    private Long id;
    private Long doctorId;
    private String doctorName;
    private LocalDate leaveDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean fullDay;
    private String reason;
    private LocalDateTime createdAt;
}
