package ra.demo.model.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClinicInfoResponse {
    private String clinicName;
    private String tagline;
    private String address;
    private String hotline;
    private String email;
    private String workingHours;
    private List<String> workflowSteps;
    private List<SpecialtyResponse> specialties;
}
