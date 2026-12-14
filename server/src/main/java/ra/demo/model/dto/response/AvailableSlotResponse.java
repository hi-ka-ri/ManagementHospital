package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvailableSlotResponse {
    private String time;
    private LocalDateTime dateTime;
    private boolean available;
}
