# 🏥 ManagementHospital (MedCare+) — Hệ thống Quản lý Bệnh viện

Hệ thống quản lý bệnh viện full-stack gồm **Spring Boot 3.5 (Java 21)** và **React 19 + TypeScript + Vite + Tailwind CSS**, hỗ trợ đầy đủ 3 vai trò (**ADMIN**, **DOCTOR**, **PATIENT**), đặt lịch khám chống trùng giờ đồng thời, hồ sơ bệnh án & kê đơn thuốc gắn kho thuốc, đánh giá bác sĩ, nhật ký kiểm toán (Audit Log), dashboard thống kê, và **trợ lý tra cứu AI an toàn** tích hợp Gemini API + cơ chế dự phòng nội bộ.

---

## ✨ Tính năng chính

| Vai trò | Chức năng |
|---|---|
| **ADMIN** | Dashboard thống kê tổng quan, quản lý người dùng (khóa/mở khóa, đặt lại mật khẩu tạm ngẫu nhiên 12 ký tự buộc đổi khi đăng nhập), quản lý lịch khám, kho thuốc, hồ sơ bệnh án, kiểm duyệt đánh giá, xem Audit Log |
| **DOCTOR** | Dashboard lịch hẹn, duyệt/từ chối/hoàn thành lịch khám, lập & cập nhật hồ sơ bệnh án (upload file PDF/ảnh lên Cloudinary, tự động trừ/hoàn tồn kho thuốc), quản lý bệnh nhân, xem đánh giá |
| **PATIENT** | Tìm kiếm bác sĩ & xem đánh giá công khai, đặt lịch khám (chống trùng giờ cả bác sĩ lẫn bệnh nhân), hủy lịch, xem hồ sơ bệnh án & đơn thuốc, gửi đánh giá sau khi khám hoàn tất, cập nhật hồ sơ & đổi mật khẩu |
| **AI Assistant** | Trợ lý tra cứu theo vai trò (Gemini API cấu hình qua `GEMINI_MODEL`, mặc định `gemini-3.8-flash`), **không gửi PII lẫn chẩn đoán/đơn thuốc tự do của bệnh nhân sang LLM** (tra cứu bệnh án/đơn thuốc xử lý 100% nội bộ từ DB), chặn chẩn đoán/kê đơn & cấp cứu 115 bằng regex ranh giới từ trước khi gọi LLM, giới hạn tần suất bằng Redis (`429`) có bộ đếm dự phòng nội bộ / fail-closed khi Redis lỗi |

---

## 🏗️ Kiến trúc hệ thống

```mermaid
flowchart LR
    User["Trình duyệt (Admin / Doctor / Patient)"] --> Nginx["Client Container (Nginx + React 19 SPA)"]
    Nginx -- "Static SPA / Fallback" --> User
    Nginx -- "Reverse Proxy /api/*" --> Backend["Backend Container (Spring Boot 3.5, Java 21, non-root)"]
    Backend -- "JPA / Flyway" --> MySQL[("MySQL 8.4 (mysql_data)")]
    Backend -- "Token Blacklist & AI Rate Limit" --> Redis[("Redis 7 (redis_data)")]
    Backend -- "Upload PDF/Ảnh bệnh án" --> Cloudinary["Cloudinary"]
    Backend -- "SMTP Quên mật khẩu" --> SMTP["SMTP Server"]
    Backend -- "RestClient (x-goog-api-key, ẩn danh PII)" --> Gemini["Google Gemini API"]
```

### Công nghệ sử dụng
- **Backend**: Java 21, Spring Boot 3.5.7, Spring Security, Spring Data JPA, Spring Boot Actuator, Spring Mail, Flyway, AOP Logging, SpringDoc OpenAPI (Swagger), JJWT 0.12.7, Cloudinary SDK, Gradle 9.x.
- **Database & Cache**: MySQL 8.4 (Flyway migration + `ddl-auto=validate` ở `prod`), Redis 7 (JWT blacklist + giới hạn lượt gọi AI).
- **Frontend**: React 19, TypeScript, Vite 8, Tailwind CSS 3, React Router 7, Axios (tự động refresh token), Recharts, Lucide Icons.
- **DevOps**: Docker (multi-stage, non-root), Nginx reverse proxy, Docker Compose (healthcheck + volume bền vững), GitHub Actions CI & CD (GHCR + Self-Hosted Ubuntu Runner).

---

## 🔄 Sơ đồ các luồng chính

### 1. Xác thực JWT, Đặt lại mật khẩu tạm & Bắt buộc đổi mật khẩu
```mermaid
sequenceDiagram
    actor Admin
    actor User
    participant API as Spring Boot API
    participant DB as MySQL

    Admin->>API: PUT /api/v1/admin/users/{id}/reset-password
    API->>DB: Lưu hash mật khẩu ngẫu nhiên 12 ký tự + must_change_password=true + xóa refresh tokens
    API-->>Admin: 200 OK { temporaryPassword } (trả duy nhất 1 lần, không ghi log)

    User->>API: POST /api/v1/auth/login (mật khẩu tạm)
    API-->>User: 200 OK { accessToken, refreshToken, mustChangePassword: true }
    Note over User,API: Frontend chặn toàn bộ trang khác; Backend trả 403 cho mọi API trừ change-password/logout

    User->>API: POST /api/v1/auth/change-password
    API->>DB: Cập nhật mật khẩu mới + must_change_password=false + xóa refresh tokens
    API-->>User: 200 OK -> Chuyển hướng đăng nhập lại bằng mật khẩu mới
```

### 2. Đặt lịch khám an toàn đồng thời
```mermaid
sequenceDiagram
    actor Patient
    participant API as AppointmentService
    participant DB as MySQL

    Patient->>API: POST /api/v1/patient/appointments
    API->>DB: Khóa PESSIMISTIC_WRITE 2 dòng users theo thứ tự ID tăng dần (tránh deadlock)
    API->>DB: Kiểm tra trùng giờ bác sĩ (PENDING/APPROVED)
    API->>DB: Kiểm tra trùng giờ bệnh nhân (PENDING/APPROVED)
    alt Trùng lịch bác sĩ hoặc bệnh nhân
        API-->>Patient: 409 Conflict
    else Hợp lệ
        API->>DB: Lưu Appointment (PENDING)
        API-->>Patient: 201 Created
    end
```

### 3. Trợ lý tra cứu AI an toàn (Ẩn danh + Rate Limit Redis)
```mermaid
sequenceDiagram
    actor User
    participant API as AiAssistantService
    participant Redis
    participant DB as MySQL
    participant LLM as GeminiLlmClient (RestClient)

    User->>API: POST /api/v1/ai/chat
    API->>Redis: INCR ai:ratelimit:user:{id} (TTL 3600s, tối đa 20/giờ)
    alt Vượt ngưỡng
        API-->>User: 429 Too Many Requests
    else Hợp lệ
        alt Phát hiện triệu chứng cấp cứu
            API-->>User: Cảnh báo gọi cấp cứu 115 ngay (không gọi LLM)
        else Tra cứu bình thường
            API->>DB: Truy vấn theo doctorId / patientId (không findAll)
            API->>LLM: Gửi ngữ cảnh đã ẩn danh PII + system instruction an toàn (timeout + retry)
            alt LLM thành công
                LLM-->>API: Phản hồi tra cứu
            else LLM lỗi / timeout / chưa cấu hình key
                API->>API: Dự phòng rule-based (lấy bác sĩ từ DB, không kê đơn)
            end
            API-->>User: 200 OK (kèm cảnh báo "chỉ mang tính tham khảo")
        end
    end
```

---

## 🚀 Cách chạy trên máy cục bộ (Profile `dev`)

### Yêu cầu
- Java 21, Node.js 22+, MySQL 8+, Redis 7+ (có thể dùng `docker compose -f server/docker-compose.redis.yml up -d`).

### 1. Chạy Backend (`server/`)
```bash
cd server
cp .env.example .env
# Điền DB_PASSWORD, JWT_SECRET (>= 32 ký tự), và (tùy chọn) MAIL_*, CLOUDINARY_*, GEMINI_API_KEY
```
Xuất biến môi trường rồi khởi động (profile `dev` tự seed dữ liệu mẫu **chỉ khi DB trống** và không bao giờ xóa dữ liệu khi khởi động lại):
```bash
# Linux/macOS
set -a && source .env && set +a
./gradlew bootRun

# Windows PowerShell
Get-Content .env | Where-Object { $_ -and $_ -notmatch '^#' } | ForEach-Object {
  $k, $v = $_ -split '=', 2; [System.Environment]::SetEnvironmentVariable($k, $v)
}
.\gradlew.bat bootRun
```
- API chạy tại `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Healthcheck: `http://localhost:8080/actuator/health`

### 2. Chạy Frontend (`client/`)
```bash
cd client
cp .env.example .env
npm ci
npm run dev
```
- Frontend chạy tại `http://localhost:5173` (Vite proxy tự chuyển `/api/*` tới `http://localhost:8080`).

### 3. Chạy kiểm thử & build
```bash
# Backend
cd server && ./gradlew build

# Frontend
cd client && npm run lint && npm run build
```

---

## 🐳 Cách chạy toàn bộ hệ thống bằng Docker Compose

Từ thư mục gốc `ManagementHospital/`:

```bash
cp .env.example .env
# Mở .env và đặt mật khẩu mạnh cho:
# MYSQL_ROOT_PASSWORD, MYSQL_PASSWORD, JWT_SECRET (>= 32 ký tự), ADMIN_PASSWORD
docker compose up --build -d
```

Kiểm tra trạng thái các container:
```bash
docker compose ps
curl http://localhost:8080/actuator/health
```
- Ứng dụng web (Nginx + SPA + proxy `/api`): `http://localhost`
- Backend API: `http://localhost:8080`
- Dữ liệu MySQL & Redis được lưu bền vững trong volume `mysql_data` và `redis_data`. Khi chạy `docker compose restart` hoặc `docker compose down && docker compose up -d`, toàn bộ dữ liệu vẫn được giữ nguyên.
- Ở profile `prod`, Flyway tự động chạy migration [V1__init_schema.sql](server/src/main/resources/db/migration/V1__init_schema.sql) với `ddl-auto=validate`, và `AdminBootstrapInitializer` tự tạo tài khoản ADMIN đầu tiên từ `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` nếu chưa có ADMIN nào.

---

## 🔑 Biến môi trường

Tham khảo file mẫu [.env.example](.env.example) ở thư mục gốc (và [server/.env.example](server/.env.example), [client/.env.example](client/.env.example)). **Tuyệt đối không commit file `.env` thật.**

| Biến môi trường | Bắt buộc (prod) | Mặc định | Mô tả |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Có | `prod` (Docker) / `dev` (local) | Profile Spring (`dev` hoặc `prod`) |
| `CLIENT_PORT` / `BACKEND_PORT` | Không | `80` / `8080` | Cổng mở ra máy chủ |
| `MYSQL_DATABASE` | Có | `hospital_management_api` | Tên database MySQL |
| `MYSQL_ROOT_PASSWORD` | Có | — | Mật khẩu root MySQL |
| `MYSQL_USER` / `MYSQL_PASSWORD` | Có | `hospital_user` / — | Tài khoản & mật khẩu ứng dụng MySQL |
| `JWT_SECRET` | Có | — | Khóa ký HS256 (tối thiểu 32 ký tự ngẫu nhiên) |
| `JWT_ACCESS_EXPIRATION_MS` | Không | `900000` (15 phút) | Thời hạn access token (ms) |
| `JWT_REFRESH_EXPIRATION_MS` | Không | `604800000` (7 ngày) | Thời hạn refresh token (ms) |
| `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Khuyến nghị | — | Tạo tài khoản ADMIN đầu tiên khi DB prod chưa có ADMIN |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Có (Docker tự điền) | `redis` / `6379` / rỗng | Kết nối Redis cho token blacklist & AI rate limit |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Khi dùng upload | rỗng | Cấu hình Cloudinary upload file bệnh án |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | Khi dùng quên mật khẩu | `smtp.gmail.com:587` | Cấu hình SMTP gửi email đặt lại mật khẩu |
| `FRONTEND_URL` | Có | `http://localhost` | URL frontend dùng trong link email đặt lại mật khẩu |
| `CORS_ALLOWED_ORIGINS` | Có | `http://localhost,http://localhost:5173` | Danh sách origin được phép gọi API (phân cách bằng dấu phẩy) |
| `GEMINI_API_KEY` | Tùy chọn | rỗng | Khóa API Google Gemini (bỏ trống sẽ chạy rule-based) |
| `GEMINI_MODEL` | Không | `gemini-3.8-flash` | Tên model Gemini API (kiểm tra danh sách model khả dụng theo API key của bạn bằng `curl -s -H "x-goog-api-key: $GEMINI_API_KEY" https://generativelanguage.googleapis.com/v1beta/models`) |
| `AI_RATE_LIMIT_MAX_REQUESTS` / `AI_RATE_LIMIT_WINDOW_SECONDS` / `AI_RATE_LIMIT_FAIL_CLOSED` | Không | `20` / `3600` / `false` | Giới hạn lượt gọi AI/user; khi Redis gián đoạn `false` dùng bộ đếm nội bộ cùng ngưỡng (không bao giờ mở vô hạn), `true` từ chối ngay |
| `SWAGGER_ENABLED` | Không | `false` (prod) | Bật/tắt Swagger UI trên môi trường production |
| `BACKEND_IMAGE` / `CLIENT_IMAGE` | Khi chạy CD | local | Đường dẫn image trên GHCR (CD tự truyền theo commit SHA) |

---

## 👤 Tài khoản demo (chỉ tự tạo ở profile `dev` khi DB trống)

| Vai trò | Username | Email | Mật khẩu |
|---|---|---|---|
| **ADMIN** | `admin` | `admin@hospital.com` | `123456` |
| **DOCTOR** | `doctor1` | `doctor1@hospital.com` | `123456` |
| **DOCTOR** | `doctor2` | `doctor2@hospital.com` | `123456` |
| **DOCTOR** | `doctor3` | `doctor3@hospital.com` | `123456` |
| **PATIENT** | `patient1` | `patient1@gmail.com` | `123456` |
| **PATIENT** | `patient2` | `patient2@gmail.com` | `123456` |

> Ở profile `prod`, dữ liệu demo **không** được seed; tài khoản admin đầu tiên được khởi tạo từ `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.

---

## 🤖 CI/CD với GitHub Actions & Self-Hosted Runner (Ubuntu)

### Quy trình hoạt động
1. **CI** ([.github/workflows/ci.yml](.github/workflows/ci.yml)): Chạy tự động trên mọi `push` và `pull_request` vào `main`:
   - `backend`: JDK 21 + cache Gradle + `./gradlew build` + upload báo cáo JUnit làm artifact.
   - `frontend`: Node 22 + `npm ci` + `npm run lint` + `npm run build`.
   - `docker-config`: Kiểm tra cú pháp `docker-compose.yml`.
2. **CD** ([.github/workflows/cd.yml](.github/workflows/cd.yml)): Chỉ kích hoạt khi `push` vào `main` và workflow **CI** đã **xanh** (hoặc chạy tay bằng `workflow_dispatch`):
   - Job `build-and-push` (`ubuntu-latest`): Build 2 image backend & client, đẩy lên **GitHub Container Registry (GHCR)** với tag `sha-<12-ký-tự>` và `latest`.
   - Job `deploy` (`self-hosted`, **không cần SSH / không cần IP công khai**): Chạy trực tiếp trên máy Ubuntu tự quản, pull image mới từ GHCR, chạy `docker compose --env-file .env up -d --no-build --remove-orphans`, rồi kiểm tra `/actuator/health` đến khi trả `"status":"UP"`.

### GitHub Secrets & Variables cần cấu hình
- **GitHub Secrets** (`Settings → Secrets and variables → Actions → Secrets`):
  - Không bắt buộc thêm secret nếu package GHCR thuộc cùng repository vì workflow dùng sẵn `GITHUB_TOKEN` (quyền `packages: write/read`).
  - *(Tùy chọn)* `GHCR_READ_TOKEN`: Personal Access Token (classic, quyền `read:packages`) chỉ cần khi runner kéo image từ package private ở tổ chức khác.
- **GitHub Variables** (`Settings → Secrets and variables → Actions → Variables`):
  - *(Tùy chọn)* `DEPLOY_DIR`: Đường dẫn thư mục deploy trên máy Ubuntu (mặc định: `/opt/management-hospital`).

### Hướng dẫn từng bước cài đặt & đăng ký Self-Hosted Runner trên Ubuntu

1. **Cài Docker Engine & Docker Compose plugin trên Ubuntu**:
   ```bash
   sudo apt-get update && sudo apt-get install -y ca-certificates curl gnupg
   curl -fsSL https://get.docker.com | sudo sh
   ```
2. **Tạo user riêng cho runner (không chạy bằng `root`) và cấp quyền Docker**:
   ```bash
   sudo useradd -m -s /bin/bash ghrunner
   sudo usermod -aG docker ghrunner
   ```
3. **Chuẩn bị thư mục deploy và file `.env` trên máy Ubuntu**:
   ```bash
   sudo mkdir -p /opt/management-hospital
   sudo chown -R ghrunner:ghrunner /opt/management-hospital
   # Tạo file /opt/management-hospital/.env từ .env.example (điền toàn bộ secret thật)
   sudo -u ghrunner nano /opt/management-hospital/.env
   sudo chmod 600 /opt/management-hospital/.env
   ```
   Các biến bắt buộc cần đặt trong `/opt/management-hospital/.env`:
   - `SPRING_PROFILES_ACTIVE=prod`
   - `CLIENT_PORT=80`, `BACKEND_PORT=8080`
   - `MYSQL_DATABASE`, `MYSQL_ROOT_PASSWORD`, `MYSQL_USER`, `MYSQL_PASSWORD`
   - `JWT_SECRET` (tối thiểu 32 ký tự ngẫu nhiên, sinh bằng `openssl rand -base64 48`)
   - `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`
   - `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`
   - Tùy chọn theo tính năng: `CLOUDINARY_*`, `MAIL_*`, `GEMINI_API_KEY`, `GEMINI_MODEL=gemini-3.8-flash`, `SWAGGER_ENABLED=false`.
4. **Tải và đăng ký GitHub Actions Runner**:
   - Trên GitHub repo, vào **Settings → Actions → Runners → New self-hosted runner → Linux (x64)** để lấy lệnh tải & token đăng ký mới nhất.
   - Chạy dưới user `ghrunner`:
     ```bash
     sudo su - ghrunner
     mkdir -p ~/actions-runner && cd ~/actions-runner
     # Dán lệnh curl + tar + ./config.sh --url https://github.com/<owner>/<repo> --token <TOKEN> từ trang GitHub
     exit
     ```
5. **Cài runner chạy nền như `systemd` service** (tự khởi động cùng máy Ubuntu):
   ```bash
   cd /home/ghrunner/actions-runner
   sudo ./svc.sh install ghrunner
   sudo ./svc.sh start
   sudo ./svc.sh status
   ```
6. **Kiểm tra**: Vào **Settings → Actions → Runners** trên GitHub thấy runner ở trạng thái **Idle (xanh)**. Mỗi lần merge vào `main` và CI xanh, CD sẽ tự động cập nhật container trên máy Ubuntu.

> [!WARNING]
> ### Rủi ro bảo mật của Self-Hosted Runner & biện pháp giảm thiểu
> - **Tuyệt đối không dùng self-hosted runner cho Pull Request từ repo công khai (public)**: Bất kỳ ai mở PR đều có thể sửa workflow để thực thi lệnh tùy ý trên máy Ubuntu và đọc `/opt/management-hospital/.env` hoặc truy cập Docker socket (tương đương quyền `root` trên host).
> - **Biện pháp đã áp dụng trong dự án này**:
>   1. `ci.yml` (chạy trên PR) chỉ chạy trên **GitHub-hosted `ubuntu-latest`**.
>   2. `cd.yml` chỉ chạy trên `self-hosted` sau khi **push trực tiếp vào nhánh `main`** và CI đã xanh. Hãy bật **Branch Protection** cho nhánh `main` (bắt buộc review + status check `CI` pass).
>   3. Nếu repo là **public**, nên cân nhắc giữ runner trong môi trường mạng tách biệt (VM riêng), bảo vệ `.env` bằng `chmod 600`, không lưu secret khác trên máy Ubuntu, và cập nhật hệ điều hành/Docker định kỳ.

---

## 📸 Ảnh chụp giao diện

Đặt ảnh chụp màn hình vào thư mục [docs/screenshots/](docs/screenshots/README.md) theo đúng tên file bên dưới để tự hiển thị:

| Màn hình | Ảnh xem trước |
|---|---|
| Đăng nhập & Bắt buộc đổi mật khẩu | ![Login](docs/screenshots/login.png) |
| Dashboard Quản trị (Admin) | ![Admin Dashboard](docs/screenshots/admin-dashboard.png) |
| Quản lý người dùng & Modal mật khẩu tạm | ![Admin Users](docs/screenshots/admin-users-reset.png) |
| Lịch khám & Hồ sơ bệnh án (Bác sĩ) | ![Doctor Records](docs/screenshots/doctor-records.png) |
| Đặt lịch khám (Bệnh nhân) | ![Patient Booking](docs/screenshots/patient-booking.png) |
| Trợ lý tra cứu AI (kèm cảnh báo tham khảo) | ![AI Widget](docs/screenshots/ai-chat-widget.png) |

---

## 📚 Tài liệu API

- **Swagger UI** (khi `SWAGGER_ENABLED=true` hoặc profile `dev`): `http://localhost:8080/swagger-ui.html`
- **Postman Collection**: [server/HospitalManagementAPI.postman_collection.json](server/HospitalManagementAPI.postman_collection.json)
- **Chi tiết Backend**: [server/README.md](server/README.md)
