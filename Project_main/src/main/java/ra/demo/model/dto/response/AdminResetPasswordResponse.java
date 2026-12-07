package ra.demo.model.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Phản hồi khi quản trị viên đặt lại mật khẩu tạm thời cho người dùng")
public class AdminResetPasswordResponse {
    @Schema(description = "Mật khẩu tạm thời ngẫu nhiên 12 ký tự, chỉ hiển thị duy nhất một lần")
    private String temporaryPassword;
}
