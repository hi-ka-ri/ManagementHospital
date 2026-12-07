package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopDoctorResponse {
    private Long doctorId;
    private String doctorName;
    private String email;
    private String phone;
    private long appointmentCount;
}
