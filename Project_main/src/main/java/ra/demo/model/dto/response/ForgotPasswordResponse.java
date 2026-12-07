package ra.demo.model.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Phản hồi chung cho yêu cầu quên mật khẩu (không tiết lộ email có tồn tại hay không)")
public class ForgotPasswordResponse {
    @Schema(description = "Thông báo hướng dẫn kiểm tra email")
    private String note;
}
