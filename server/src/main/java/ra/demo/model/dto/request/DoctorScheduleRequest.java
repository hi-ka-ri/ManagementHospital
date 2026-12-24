package ra.demo.model.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorScheduleRequest {
    /** 1 = Thứ 2 .. 7 = Chủ nhật */
    @NotNull(message = "Thứ trong tuần là bắt buộc")
    @Min(value = 1, message = "Thứ trong tuần phải từ 1 (Thứ 2) đến 7 (Chủ nhật)")
    @Max(value = 7, message = "Thứ trong tuần phải từ 1 (Thứ 2) đến 7 (Chủ nhật)")
    private Integer dayOfWeek;

    @NotNull(message = "Giờ bắt đầu ca là bắt buộc")
    private LocalTime startTime;

    @NotNull(message = "Giờ kết thúc ca là bắt buộc")
    private LocalTime endTime;

    @Builder.Default
    private boolean active = true;
}
