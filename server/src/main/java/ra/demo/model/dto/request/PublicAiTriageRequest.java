package ra.demo.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PublicAiTriageRequest {
    @NotBlank(message = "Vui lòng mô tả triệu chứng hiện tại của bạn")
    @Size(max = 1000, message = "Mô tả triệu chứng tối đa 1000 ký tự")
    private String symptoms;
}
