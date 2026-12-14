package ra.demo.model.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpecialtyResponse {
    private Long id;
    private String code;
    private String name;
    private String roomNumber;
    private String description;
    private String commonSymptoms;
    private Double consultationFee;
    private List<PublicDoctorResponse> doctors;
}
