# HospitalManagementAPI

Project Java Web Service RESTful API theo SRS **Hệ thống quản lý bệnh viện** — môn IT211.

> **Swagger UI**: http://localhost:8080/swagger-ui.html  
> **OpenAPI JSON**: http://localhost:8080/v3/api-docs

---

## Chức năng đã triển khai

### 🔐 Authentication (FR-01 → FR-03, FR-10)

| Code | Endpoint | Mô tả |
|------|----------|-------|
| FR-01 | `POST /api/v1/auth/login` | Đăng nhập, trả JWT + RefreshToken |
| FR-02 | `POST /api/v1/auth/refresh` | Làm mới AccessToken bằng RefreshToken |
| FR-03 | `POST /api/v1/auth/logout` | Đăng xuất + blacklist token (Redis) |
| FR-04 | `POST /api/v1/auth/register` | Đăng ký tài khoản Patient |
| FR-10 | `POST /api/v1/auth/forgot-password` | Gửi email đặt lại mật khẩu |
| FR-10 | `POST /api/v1/auth/reset-password` | Đặt lại mật khẩu bằng token email |

### 👨‍💼 ADMIN — Quản lý người dùng (FR-05)

| Endpoint | Mô tả |
|----------|-------|
| `GET  /api/v1/admin/users` | Danh sách user (tìm kiếm, phân trang) |
| `GET  /api/v1/admin/users/{id}` | Chi tiết user |
| `POST /api/v1/admin/users` | Tạo user mới |
| `PUT  /api/v1/admin/users/{id}` | Cập nhật user |
| `PUT  /api/v1/admin/users/{id}/deactivate` | Vô hiệu hóa user |
| `PUT  /api/v1/admin/users/{id}/activate` | Kích hoạt lại user |
| `PUT  /api/v1/admin/users/{id}/reset-password` | Reset mật khẩu về `123456` |
| `GET  /api/v1/admin/users/role/{role}` | Lọc user theo role |
| `GET  /api/v1/admin/users/inactive` | Danh sách user bị vô hiệu hóa |

### 👨‍💼 ADMIN — Dashboard & Thống kê (FR-11)

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/admin/dashboard/stats` | Tổng quan: users, lịch khám, bệnh án, đánh giá |
| `GET /api/v1/admin/dashboard/appointments-by-status` | Số lịch khám theo trạng thái |
| `GET /api/v1/admin/dashboard/appointments-by-month` | Số lịch khám theo tháng trong năm |
| `GET /api/v1/admin/dashboard/top-doctors` | Top bác sĩ có nhiều lịch nhất |
| `GET /api/v1/admin/dashboard/users-by-role` | Số user theo từng role |

### 👨‍💼 ADMIN — Quản lý lịch khám

| Endpoint | Mô tả |
|----------|-------|
| `GET    /api/v1/admin/appointments` | Tất cả lịch khám (phân trang) |
| `GET    /api/v1/admin/appointments/today` | Lịch khám hôm nay |
| `GET    /api/v1/admin/appointments/filter` | Lọc theo: status, doctorId, patientId, from, to |
| `PUT    /api/v1/admin/appointments/{id}/status` | Cập nhật trạng thái lịch khám |
| `DELETE /api/v1/admin/appointments/{id}` | Xóa lịch khám |

### 👨‍💼 ADMIN — Quản lý bệnh án

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/admin/records` | Tất cả bệnh án (phân trang) |
| `GET /api/v1/admin/records/{id}` | Chi tiết bệnh án |
| `GET /api/v1/admin/records/filter` | Lọc theo: doctorId, patientId, from, to |

### 👨‍💼 ADMIN — Quản lý đánh giá (Review)

| Endpoint | Mô tả |
|----------|-------|
| `GET    /api/v1/admin/reviews` | Tất cả đánh giá (phân trang) |
| `DELETE /api/v1/admin/reviews/{id}` | Xóa đánh giá vi phạm |

### 👨‍💼 ADMIN — Audit Log (FR-11)

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/admin/audit-logs` | Xem log hành động (phân trang) |
| `GET /api/v1/admin/audit-logs/filter` | Lọc theo: username, action, from, to |

### 👨‍⚕️ DOCTOR — Dashboard & Lịch khám (FR-08)

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/doctor/dashboard` | Tổng quan: tổng lịch, hôm nay, đang chờ, hoàn thành, tổng bệnh án |
| `GET /api/v1/doctor/appointments` | Toàn bộ lịch khám (phân trang) |
| `GET /api/v1/doctor/appointments/today` | Lịch khám hôm nay |
| `GET /api/v1/doctor/appointments/filter` | Lọc theo: status, from, to |
| `PUT /api/v1/doctor/appointments/{id}/status` | Duyệt / từ chối / hoàn thành lịch |

### 👨‍⚕️ DOCTOR — Bệnh án (FR-09)

| Endpoint | Mô tả |
|----------|-------|
| `POST /api/v1/doctor/records/upload` | Upload bệnh án kèm file (multipart) |
| `GET  /api/v1/doctor/records` | Danh sách bệnh án do bác sĩ tạo |
| `GET  /api/v1/doctor/records/{id}` | Chi tiết bệnh án |
| `PUT  /api/v1/doctor/records/{id}` | Sửa chẩn đoán |
| `GET  /api/v1/doctor/records/patient/{patientId}` | Bệnh án của bệnh nhân do bác sĩ này tạo |

### 👨‍⚕️ DOCTOR — Hồ sơ & Bệnh nhân

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/doctor/profile` | Xem hồ sơ cá nhân |
| `PUT /api/v1/doctor/profile` | Cập nhật họ tên, số điện thoại |
| `GET /api/v1/doctor/patients` | Danh sách bệnh nhân từng khám |
| `GET /api/v1/doctor/reviews` | Đánh giá bệnh nhân gửi cho bác sĩ |

### 🧑‍⚕️ PATIENT — Đặt lịch & Lịch sử (FR-06, FR-07)

| Endpoint | Mô tả |
|----------|-------|
| `POST /api/v1/patient/appointments` | Đặt lịch khám mới |
| `GET  /api/v1/patient/appointments` | Lịch sử toàn bộ lịch khám |
| `GET  /api/v1/patient/appointments/{id}` | Chi tiết lịch khám |
| `GET  /api/v1/patient/appointments/upcoming` | Lịch khám sắp tới (PENDING/APPROVED) |
| `PUT  /api/v1/patient/appointments/{id}/cancel` | Hủy lịch khám |

### 🧑‍⚕️ PATIENT — Bệnh án, Đánh giá & Bác sĩ

| Endpoint | Mô tả |
|----------|-------|
| `GET  /api/v1/patient/records` | Danh sách bệnh án của bản thân |
| `GET  /api/v1/patient/records/{id}` | Chi tiết bệnh án |
| `POST /api/v1/patient/reviews` | Gửi đánh giá sau lịch khám COMPLETED |
| `GET  /api/v1/patient/reviews` | Xem đánh giá của bản thân |
| `GET  /api/v1/patient/doctors` | Danh sách bác sĩ đang hoạt động |
| `GET  /api/v1/patient/doctors/search?name=` | Tìm kiếm bác sĩ theo tên |
| `GET  /api/v1/patient/profile` | Xem hồ sơ cá nhân |
| `PUT  /api/v1/patient/profile` | Cập nhật họ tên, số điện thoại |

### 🌐 PUBLIC — Hồ sơ bác sĩ công khai

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/reviews/doctors/{doctorId}` | Đánh giá của một bác sĩ |
| `GET /api/v1/reviews/doctors/{doctorId}/profile` | Hồ sơ bác sĩ + điểm trung bình + 5 review gần nhất |

---

## Tài khoản mẫu

| Role | Username | Password |
|------|----------|----------|
| Admin | `admin` | `123456` |
| Doctor | `doctor` | `123456` |
| Patient | `patient` | `123456` |

---

## Công nghệ sử dụng

| Nhóm | Công nghệ |
|------|-----------|
| Backend | Spring Boot 3.5, Spring Security, Spring Data JPA |
| Bảo mật | JWT (JJWT 0.12.7), Refresh Token, Redis Token Blacklist |
| Database | MySQL (JPA/Hibernate, ddl-auto=update) |
| Cloud | Cloudinary SDK (upload file bệnh án) |
| Logging | AOP `@Around` đo thời gian thực hiện (LoggingAspect) |
| Tài liệu API | SpringDoc OpenAPI / Swagger UI |
| Test | JUnit 5, Mockito, Spring Boot Test (17+ unit tests) |
| Build | Gradle 9.x, Java 21 |

---

## Chạy project

### 1. Chuẩn bị database

Tạo database MySQL hoặc để `createDatabaseIfNotExist=true` tự tạo. Chỉnh sửa trong `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/hospital_db?createDatabaseIfNotExist=true
spring.datasource.username=root
spring.datasource.password=your_password
```

### 2. Cấu hình Cloudinary (cho upload file)

```properties
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret
```

### 3. Chạy Redis (cho Token Blacklist)

```bash
docker compose -f docker-compose.redis.yml up -d
```

### 4. Chạy ứng dụng

```bash
./gradlew bootRun
```

### 5. Chạy test

```bash
./gradlew test
```

---

## Chức năng nâng cao theo bảng điểm

### FR-11 — AOP Logging
`LoggingAspect` dùng `@Around` ghi log thời gian thực hiện cho toàn bộ method trong tầng Service.

### FR-12 — Unit Test
17+ unit test bao gồm:
- **Service**: `AppointmentServiceImplTest`, `MedicalRecordServiceImplTest`, `UserServiceImplTest`, `ReviewServiceImplTest`, `AdminDashboardServiceImplTest`
- **Controller**: `AdminUserControllerTest`, `AuthControllerTest`, `PatientAppointmentControllerTest`, `ReviewControllerTest`

### FR-13 — Redis Token Blacklist
AccessToken bị blacklist sau khi logout, lưu trong Redis với TTL = thời gian hết hạn token.

### Swagger / OpenAPI
Tài liệu API tự động tại: **http://localhost:8080/swagger-ui.html**

---

## Cấu trúc thư mục (Backend)

```
src/main/java/ra/demo/
├── controller/          # REST Controllers (9 files)
├── service/             # Service interfaces + implementations
├── repository/          # Spring Data JPA Repositories
├── model/
│   ├── entity/          # JPA Entities: User, Appointment, MedicalRecord, Review, AuditLog, ...
│   ├── dto/             # Request/Response DTOs
│   └── enums/           # AppointmentStatus, RoleName
├── security/            # JWT filter, UserDetailsService
├── config/              # Security config, Redis config
├── aspect/              # AOP LoggingAspect
├── exception/           # GlobalExceptionHandler, custom exceptions
└── mapper/              # ResponseMapper
```
