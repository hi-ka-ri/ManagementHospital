package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicAiTriageResponse {
    private String reply;
    private boolean emergency;
    private SpecialtyResponse recommendedSpecialty;
    private String suggestedSymptoms;
    private String disclaimer;
}
