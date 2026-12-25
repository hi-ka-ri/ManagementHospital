package ra.demo.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabResultRequest {
    @NotBlank(message = "Tên xét nghiệm là bắt buộc")
    @Size(max = 255)
    private String testName;

    @NotBlank(message = "Kết quả đo là bắt buộc")
    @Size(max = 255)
    private String resultValue;

    @Size(max = 50)
    private String unit;

    @Size(max = 100)
    private String referenceRange;

    @Builder.Default
    private boolean abnormal = false;

    @Size(max = 1000)
    private String note;

    @Size(max = 1000)
    private String attachmentUrl;
}
