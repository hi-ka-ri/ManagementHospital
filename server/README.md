# HospitalManagementAPI (Backend)

RESTful API cho hệ thống quản lý bệnh viện **MedCare+**, xây dựng với **Spring Boot 3.5.7**, **Java 21**, **MySQL 8.4**, **Flyway**, **Redis**, **JWT**, **Cloudinary**, **SMTP Mail**, và **Gemini AI**.

> Xem tài liệu tổng quan kiến trúc, Docker Compose và CI/CD tại [README.md](../README.md) ở thư mục gốc.
>
> **Swagger UI** (profile `dev` hoặc `SWAGGER_ENABLED=true`): `http://localhost:8080/swagger-ui.html`  
> **Healthcheck (Actuator)**: `http://localhost:8080/actuator/health`

---

## Nhóm API chính

| Nhóm | Endpoint tiêu biểu | Ghi chú |
|---|---|---|
| **Auth** | `POST /api/v1/auth/login`, `register`, `refresh`, `logout`, `change-password`, `forgot-password`, `reset-password` | Phân biệt claim `type` (`access`/`refresh`), blacklist token trên Redis, quên mật khẩu gửi email thật qua SMTP (token 1 lần, hạn 30 phút, không lộ email tồn tại) |
| **Admin — Users** | `GET/POST/PUT/DELETE /api/v1/admin/users`, `PUT /{id}/activate`, `PUT /{id}/reset-password` | Reset mật khẩu sinh chuỗi ngẫu nhiên 12 ký tự trả về 1 lần trong `data.temporaryPassword` và đặt `mustChangePassword=true` |
| **Admin — Quản trị** | `/api/v1/admin/dashboard/**`, `/appointments/**`, `/medicines/**`, `/records/**`, `/reviews/**`, `/audit-logs/**` | Dashboard thống kê, kho thuốc, kiểm duyệt đánh giá, Audit Log qua AOP |
| **Doctor** | `/api/v1/doctor/dashboard`, `/appointments/**`, `/records/**`, `/medicines`, `/patients`, `/reviews`, `/profile` | Quản lý lịch khám, upload bệnh án kèm file lên Cloudinary, tự động trừ/hoàn kho thuốc |
| **Patient** | `/api/v1/patient/appointments/**`, `/records/**`, `/reviews`, `/doctors/**`, `/profile` | Đặt lịch chống trùng giờ cả bác sĩ & bệnh nhân bằng `PESSIMISTIC_WRITE` lock |
| **Public** | `GET /api/v1/reviews/doctors/{doctorId}`, `GET /api/v1/reviews/doctors/{doctorId}/profile`, `GET /actuator/health` | Xem hồ sơ công khai bác sĩ, đánh giá và healthcheck |
| **AI Assistant** | `POST /api/v1/ai/chat` | Tra cứu dữ liệu hệ thống (ẩn danh PII, không chẩn đoán/kê đơn, giới hạn 20 lượt/giờ/user bằng Redis trả `429`, có fallback rule-based) |

---

## Chạy cục bộ (Profile `dev`)

```bash
cp .env.example .env
# Cấu hình DB_PASSWORD, JWT_SECRET (>= 32 ký tự), và các biến tùy chọn
docker compose -f docker-compose.redis.yml up -d
./gradlew bootRun
```

## Chạy kiểm thử (JUnit 5 + Mockito + Flyway Validate)

```bash
./gradlew build
```

Bộ test sử dụng profile `test` (H2 chế độ MySQL, không cần MySQL/Redis/Gemini thật), bao gồm:
- `FlywaySchemaValidationTest`: chạy `V1__init_schema.sql` và xác thực `ddl-auto=validate` với `MySQLDialect`.
- `AiAssistantServiceImplTest` & `GeminiLlmClientTest`: kiểm tra ẩn danh PII, fallback khi LLM timeout/lỗi, HTTP 429 rate limit, cảnh báo cấp cứu 115, header `x-goog-api-key` và retry giới hạn.
- `AuthServiceImplTest` & `JwtAuthFilterTest`: kiểm tra login, refresh (chặn access token), logout, forgot/reset password (hết hạn/đã dùng), chặn refresh token & blacklisted token, và cưỡng chế `mustChangePassword`.
- `AppointmentServiceImplTest`, `UserServiceImplTest`, `MedicalRecordServiceImplTest`, `ReviewServiceImplTest`, `AdminDashboardServiceImplTest`, và các Controller tests.
