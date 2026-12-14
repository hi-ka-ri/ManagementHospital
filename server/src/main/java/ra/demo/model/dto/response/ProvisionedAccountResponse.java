package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProvisionedAccountResponse {
    private boolean newlyCreated;
    private String patientCode;
    private String username;
    private String temporaryPassword;
    private String message;
}
