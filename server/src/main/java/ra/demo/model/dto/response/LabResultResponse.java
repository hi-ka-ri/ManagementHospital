package ra.demo.model.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabResultResponse {
    private Long id;
    private String testName;
    private String resultValue;
    private String unit;
    private String referenceRange;
    private boolean abnormal;
    private String note;
    private String attachmentUrl;
    private LocalDateTime createdAt;
}
