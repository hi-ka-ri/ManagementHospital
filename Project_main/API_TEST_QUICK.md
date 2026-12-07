# API TEST NHANH - HospitalManagementAPI

## 1. Login Admin
POST http://localhost:8080/api/v1/auth/login

Body:
{
"username": "admin",
"password": "123456"
}
## 2. Login Patient
POST http://localhost:8080/api/v1/auth/login

Body:
{
"username": "patient",
"password": "123456"
}
## 3. Login Doctor
POST http://localhost:8080/api/v1/auth/login

Body:
{
"username": "doctor2",
"password": "123456"
}
## 4. Tạo bác sĩ bằng Admin
POST http://localhost:8080/api/v1/admin/users

Header:
Authorization: Bearer <ADMIN_ACCESS_TOKEN>

Body:
{
"username": "doctor2",
"email": "doctor2@hospital.com",
"fullName": "Doctor Two",
"password": "123456",
"role": "DOCTOR",
"active": true
}
## 5. Tạo Patient bằng Admin
POST http://localhost:8080/api/v1/admin/users

Header:
Authorization: Bearer <ADMIN_ACCESS_TOKEN>

Body:
{
"username": "patient2",
"email": "patient2@hospital.com",
"fullName": "Patient Two",
"password": "123456",
"role": "PATIENT",
"active": true
}
## 6. Patient đặt lịch
POST http://localhost:8080/api/v1/patient/appointments

Header:
Authorization: Bearer <PATIENT_ACCESS_TOKEN>

Body:
{
"doctorId": 2,
"appointmentTime": "2026-07-01T09:00:00",
"symptomDescription": "Đau đầu, sốt"
}
## 7. Patient xem lịch sử khám
GET http://localhost:8080/api/v1/patient/appointments?page=0&size=5

Header:
Authorization: Bearer <PATIENT_ACCESS_TOKEN>
## 8. Admin xem danh sách lịch khám
GET http://localhost:8080/api/v1/admin/appointments?page=0&size=5

Header:
Authorization: Bearer <ADMIN_ACCESS_TOKEN>

## 9. Admin duyệt lịch
PUT http://localhost:8080/api/v1/admin/appointments/1/status

Header:
Authorization: Bearer <ADMIN_ACCESS_TOKEN>

Body:
{
"status": "APPROVED"
}
## 10. Doctor xem lịch của mình
GET http://localhost:8080/api/v1/doctor/appointments?page=0&size=5

Header:
Authorization: Bearer <DOCTOR_ACCESS_TOKEN>

## 11. Doctor duyệt lịch của chính mình
PUT http://localhost:8080/api/v1/doctor/appointments/1/status

Header:
Authorization: Bearer <DOCTOR_ACCESS_TOKEN>

Body:
{
"status": "APPROVED"
}

## 12. Doctor từ chối lịch
PUT http://localhost:8080/api/v1/doctor/appointments/1/status

Header:
Authorization: Bearer <DOCTOR_ACCESS_TOKEN>

Body:
{
"status": "REJECTED"
}
## 13. Doctor hoàn thành lịch
PUT http://localhost:8080/api/v1/doctor/appointments/1/status

Header:
Authorization: Bearer <DOCTOR_ACCESS_TOKEN>

Body:
{
"status": "COMPLETED"
}
## 14. Doctor upload bệnh án
POST http://localhost:8080/api/v1/doctor/records/upload

Header:
Authorization: Bearer <DOCTOR_ACCESS_TOKEN>

Body form-data:
appointmentId: 1
diagnosis: Viêm họng
file: record.pdf
## 15. Patient xem hồ sơ bệnh án
GET http://localhost:8080/api/v1/patient/records?page=0&size=5

Header:
Authorization: Bearer <PATIENT_ACCESS_TOKEN>
## 16. Đổi mật khẩu
POST http://localhost:8080/api/v1/auth/change-password

Header:
Authorization: Bearer <ACCESS_TOKEN>

Body:
{
"oldPassword": "123456",
"newPassword": "1234567"
}
## 17. Refresh token
POST http://localhost:8080/api/v1/auth/refresh

Body:
{
"refreshToken": "<REFRESH_TOKEN>"
}
## 18. Logout
POST http://localhost:8080/api/v1/auth/logout

Header:
Authorization: Bearer <ACCESS_TOKEN>


## FR-11 - Ghi log thời gian thực hiện cho tất cả chức năng

Đã bổ sung `LoggingAspect` dùng `@Around("execution(* ra.demo.service..*(..))")` để đo thời gian chạy cho toàn bộ method trong tầng Service.

Log mẫu:

```text
[AOP][TIME] UserServiceImpl.create(..) executed in 25 ms
[AOP][TIME] AppointmentServiceImpl.create(..) executed in 12 ms
[AOP][TIME][FAILED] MedicalRecordServiceImpl.upload(..) failed after 40 ms
```

Vẫn giữ các log nghiệp vụ bằng `@AfterReturning` và log lỗi bằng `@AfterThrowing`.

## FR-12 - Unit Test tối thiểu 10 test

Đã bổ sung 14 test case:

- `UserServiceImplTest`: 4 test
- `AppointmentServiceImplTest`: 4 test
- `MedicalRecordServiceImplTest`: 2 test
- `AdminUserControllerTest`: 3 test
- `AuthControllerTest`: 2 test
- `PatientAppointmentControllerTest`: 1 test

Các test dùng JUnit 5, Mockito, Spring Boot Test dependency.

Chạy test:

```bash
./gradlew test
```

## FR-13 - Redis thay TokenBlacklist Database

Đã thay cơ chế blacklist token từ MySQL sang Redis:

- Thêm dependency: `spring-boot-starter-data-redis`
- Thêm service: `TokenBlacklistService`
- `AuthServiceImpl.logout()` lưu access token vào Redis với TTL theo thời gian hết hạn JWT
- `JwtAuthFilter` kiểm tra token blacklist bằng Redis trước khi xác thực request
- Đã bỏ sử dụng `TokenBlacklistRepository` và entity `TokenBlacklist`

Chạy Redis nhanh bằng Docker:

```bash
docker compose -f docker-compose.redis.yml up -d
```

Cấu hình Redis trong `application.properties`:

```properties
spring.data.redis.host=${REDIS_HOST:localhost}
spring.data.redis.port=${REDIS_PORT:6379}
spring.data.redis.timeout=2000ms
```
