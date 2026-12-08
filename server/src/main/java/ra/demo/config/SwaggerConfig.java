package ra.demo.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Swagger / OpenAPI.
 * Truy cập (profile dev hoặc khi SWAGGER_ENABLED=true): http://localhost:8080/swagger-ui.html
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        final String securitySchemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Hospital Management API (MedCare+)")
                        .description("Hệ thống quản lý bệnh viện — Spring Boot 3.5, Java 21, MySQL, Redis, JWT, Flyway, AI Assistant.\n\n" +
                                "**Tài khoản mẫu (chỉ seed ở profile `dev` khi DB trống):**\n" +
                                "- Admin: `admin / 123456`\n" +
                                "- Doctor: `doctor1 / 123456`\n" +
                                "- Patient: `patient1 / 123456`\n\n" +
                                "**Lưu ý bảo mật:**\n" +
                                "- Đăng nhập tại `POST /api/v1/auth/login`, lấy `accessToken` rồi nhấn **Authorize** ở trên (refresh token bị từ chối ở API thông thường).\n" +
                                "- `PUT /api/v1/admin/users/{id}/reset-password` sinh mật khẩu tạm ngẫu nhiên 12 ký tự trả về duy nhất 1 lần trong `data.temporaryPassword` và đặt `mustChangePassword=true`.\n" +
                                "- `POST /api/v1/ai/chat` giới hạn theo người dùng qua Redis (trả `429` khi vượt ngưỡng).")
                        .version("2.0.0")
                        .contact(new Contact()
                                .name("ManagementHospital")
                                .email("admin@hospital.com")))
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName, new SecurityScheme()
                                .name(securitySchemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Nhập JWT accessToken (không cần prefix 'Bearer ')")));
    }
}
