package ra.demo.model.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorLeaveRequest {
    @NotNull(message = "Ngày nghỉ là bắt buộc")
    private LocalDate leaveDate;

    /** Để trống cả startTime và endTime nếu nghỉ cả ngày */
    private LocalTime startTime;

    private LocalTime endTime;

    @Size(max = 500, message = "Lý do nghỉ tối đa 500 ký tự")
    private String reason;
}
