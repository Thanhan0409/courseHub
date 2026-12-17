# CourseHub — Nền tảng Quản lý và Học Khóa học Trực tuyến

**CourseHub** là nền tảng bán và học khóa học trực tuyến (*Online Course Platform*), hỗ trợ trọn vẹn vòng đời từ biên soạn khóa học, kiểm duyệt xuất bản, thanh toán & ghi danh, đến học tập, làm bài kiểm tra (quiz), hỏi đáp (Q&A / AI Q&A), lịch học trực tuyến và theo dõi doanh thu.

Dự án được tổ chức theo mô hình **monorepo** kết hợp **Spring Boot Microservices** (Java 21, Oracle Database, Flyway, Docker Compose) tại `backend/` và **Vue 3 TypeScript SPA** (Vite, Pinia, Vue Router) tại `frontend/`.

---

## Mục lục

- [1. Tổng quan sản phẩm & Vai trò người dùng](#1-tổng-quan-sản-phẩm--vai-trò-người-dùng)
- [2. Các phân hệ nghiệp vụ cốt lõi (MVP)](#2-các-phân-hệ-nghiệp-vụ-cốt-lõi-mvp)
- [3. Kiến trúc hệ thống & Công nghệ](#3-kiến-trúc-hệ-thống--công-nghệ)
- [4. Thiết kế Cơ sở dữ liệu (Oracle)](#4-thiết-kế-cơ-sở-dữ-liệu-oracle)
- [5. Cấu trúc Repository](#5-cấu-trúc-repository)
- [6. Hướng dẫn cài đặt & Chạy nhanh](#6-hướng-dẫn-cài-đặt--chạy-nhanh)
- [7. Kiểm thử & Kiểm tra chất lượng](#7-kiểm-thử--kiểm-tra-chất-lượng)
- [8. Định hướng mở rộng & Tài liệu liên quan](#8-định-hướng-mở-rộng--tài-liệu-liên-quan)

---

## 1. Tổng quan sản phẩm & Vai trò người dùng

CourseHub phục vụ **4 nhóm vai trò** với cơ chế phân quyền tập trung tại backend:

| Vai trò | Chức năng chính |
| :--- | :--- |
| **Khách (Guest)** | Duyệt danh mục và danh sách khóa học; tìm kiếm, lọc theo chủ đề; xem mô tả khóa học, giáo trình, bài học xem thử, học phí và thông tin giảng viên. |
| **Học viên (Student)** | Đăng ký/đăng nhập; ghi danh khóa học miễn phí hoặc thanh toán khóa học trả phí; truy cập nội dung bài học và tải tài liệu; làm quiz tương tác; đặt câu hỏi cho giảng viên & AI Q&A; theo dõi tiến độ học và lịch học trực tuyến. |
| **Giảng viên (Teacher)** | Quản lý danh sách khóa học; xây dựng chương/bài học; tải lên thumbnail, video bài giảng và tài liệu; biên soạn quiz; gửi khóa học đi kiểm duyệt; quản lý học viên và lịch học online; theo dõi dashboard doanh thu gộp và lượt ghi danh. |
| **Quản trị viên (Admin)** | Quản lý tài khoản người dùng và danh mục khóa học; kiểm duyệt xuất bản (duyệt, từ chối kèm lý do, ẩn/gỡ khóa học); theo dõi lịch sử kiểm duyệt và chỉ số vận hành hệ thống. |

---

## 2. Các phân hệ nghiệp vụ cốt lõi (MVP)

1. **Xác thực, Phân quyền & Phiên đăng nhập**
   - Luồng đăng nhập/đăng ký ưu tiên email (*email-first*), mã hóa mật khẩu bằng **BCrypt**, cấp phát **RS256 Access JWT** ngắn hạn kết hợp **Rotating Opaque Refresh Token** (lưu dưới dạng mã băm SHA-256) và đồng bộ phiên làm việc đa tab trên trình duyệt.
   - Kiểm soát quyền truy cập, quyền sở hữu khóa học và quyền học bài hoàn toàn ở tầng backend theo vai trò (RBAC).

2. **Quản lý Khóa học, Giáo trình & Kiểm duyệt xuất bản**
   - **Teacher Studio**: cho phép giảng viên quản trị khóa học theo danh mục, biên tập chương (`CHAPTER`), bài học (`LESSON`), tài nguyên đính kèm (`LESSON_RESOURCE`) và quản lý học viên ghi danh.
   - Lưu trữ media (video, ảnh thumbnail, tài liệu học tập) qua dịch vụ ngoài (**Cloudinary**), cơ sở dữ liệu chỉ lưu metadata và URL.
   - **Vòng đời kiểm duyệt**: `DRAFT` (Nháp) → `PENDING` (Chờ duyệt) → `PUBLISHED` (Đã xuất bản) hoặc `REJECTED` (Bị từ chối) → `HIDDEN` (Đã ẩn). Mọi quyết định duyệt đều được ghi vết trong `COURSE_REVIEW`.

3. **Thanh toán & Ghi danh an toàn (Idempotent)**
   - **Khóa học miễn phí**: bỏ qua cổng thanh toán và tạo `ENROLLMENT` trực tiếp.
   - **Khóa học trả phí**: khởi tạo đơn hàng `COURSE_ORDER` (`PENDING_PAYMENT`) → thanh toán qua **VNPay** thông qua Payment Adapter (dễ mở rộng sang cổng thanh toán khác).
   - Quyền truy cập khóa học chỉ được kích hoạt sau khi backend xác minh callback/IPN (chữ ký, số tiền, mã đơn, trạng thái giao dịch) trong cùng giao dịch cơ sở dữ liệu và lưu `PAYMENT_EVENT` chống xử lý trùng lặp.

4. **Học tập, Theo dõi tiến độ & Quiz Studio / Player**
   - Học viên chỉ truy cập nội dung trả phí khi có `ENROLLMENT` hợp lệ (trừ bài học được bật chế độ xem thử).
   - Theo dõi trạng thái hoàn thành và vị trí xem video theo từng bài học (`LESSON_PROGRESS`).
   - **Quiz Studio & Player**: hỗ trợ tạo và làm bài kiểm tra trực quan với 5 dạng câu hỏi (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `REORDER`, `NUMERIC`), hỗ trợ tạo quiz từ nội dung/tài liệu, chấm điểm tự động và lưu lịch sử từng lần làm bài (`QUIZ_ATTEMPT`).

5. **Hỏi đáp (Q&A / AI Q&A) & Lớp học trực tuyến**
   - Hỗ trợ trao đổi hỏi đáp giữa học viên và giảng viên ngay trong khóa học, kèm trợ lý **AI Q&A** tích hợp **OpenAI Responses API** (gắn nhãn minh bạch câu trả lời từ AI).
   - Tạo và quản lý lịch học trực tuyến tích hợp **Zoom / Google Meet API** (hỗ trợ nhập link phòng họp thủ công làm phương án dự phòng).

6. **Thống kê & Quản trị vận hành**
   - **Teacher Dashboard**: thống kê doanh thu gộp, số lượng học viên ghi danh và hoạt động theo từng khóa học.
   - **Admin Console**: hàng đợi kiểm duyệt khóa học, quản lý người dùng, danh mục và số liệu tổng quan nền tảng.

---

## 3. Kiến trúc hệ thống & Công nghệ

CourseHub được thiết kế theo kiến trúc **Microservices** với **API Gateway** làm điểm vào duy nhất cho ứng dụng **Vue 3 SPA**, kết hợp **Oracle Database** (quản lý schema tập trung bằng **Flyway**) và tầng Adapter tách biệt cho các dịch vụ bên thứ ba.

### Sơ đồ kiến trúc tổng quan

```mermaid
flowchart TB
    Client["Frontend SPA - Vue 3 + TypeScript + Pinia (Vite)"]
    Gateway["API Gateway (:8000) - Spring Cloud Gateway WebMVC, CORS, Shared Swagger UI"]

    subgraph Services ["Backend Microservices (Java 21 / Spring Boot 4.1.2)"]
        Core["Core Services: Auth (:8081), Users (:8082), Courses (:8083)"]
        Domain["Domain Services (:8084 - :8094): Content, Enrollment, Payment, Learning, Q&A, Live Class, Media, Notification, Analytics"]
    end

    subgraph Data ["Data & Schema Management"]
        Oracle[("Oracle Database (ojdbc11) - 24 Tables")]
        Flyway["Flyway Migration Module (backend/db-migration)"]
    end

    subgraph External ["External Providers (via Adapters)"]
        MediaExt["Cloudinary (Video / Docs / Images)"]
        PayExt["VNPay (Payment Gateway)"]
        AIExt["OpenAI Responses API (AI Q&A)"]
        MeetExt["Zoom / Google Meet API (Live Class)"]
    end

    Client -- "HTTPS / JSON + Bearer JWT" --> Gateway
    Gateway --> Core
    Gateway --> Domain

    Core --> Oracle
    Domain --> Oracle
    Flyway -- "Versioned SQL Migrations" --> Oracle

    Domain -.-> MediaExt
    Domain -.-> PayExt
    Domain -.-> AIExt
    Domain -.-> MeetExt
```

### Danh mục Microservices & Quy hoạch cổng dịch vụ

| Service | Cổng mặc định | Trách nhiệm chính |
| :--- | :---: | :--- |
| **API Gateway** | `8000` | Cổng vào duy nhất cho Frontend, định tuyến `/api/<service>/**`, cấu hình CORS và Swagger UI tập trung (`/api/docs`). |
| **Auth Service** | `8081` | Đăng ký, đăng nhập, cấp phát & xoay vòng token (RS256 JWT + Refresh Token), quản lý vai trò & quyền. |
| **Users Service** | `8082` | Hồ sơ người dùng, trạng thái tài khoản (`ACTIVE`/`BANNED`) và quản trị người dùng. |
| **Courses Service** | `8083` | Thông tin khóa học, danh mục, gửi duyệt và kiểm duyệt xuất bản trước khi công khai. |
| **Content Service** | `8084` | Quản lý chương, bài học, tài nguyên học tập và metadata bài giảng. |
| **Enrollment Service** | `8085` | Ghi danh khóa học, trạng thái ghi danh và kiểm tra quyền truy cập nội dung học. |
| **Payment Service** | `8086` | Quản lý đơn hàng, tích hợp VNPay, xác minh webhook/IPN và tầng Payment Adapter. |
| **Learning Service** | `8087` | Quản lý quiz, ngân hàng câu hỏi, chấm điểm bài làm và tiến độ hoàn thành bài học. |
| **Q&A Service** | `8088` | Hỏi đáp học viên – giảng viên và trợ lý AI Q&A qua provider adapter. |
| **Live Class Service** | `8089` | Lịch học trực tuyến và tích hợp link phòng họp Zoom / Google Meet. |
| **Media Service** | `8090` | Xử lý tải lên và quản lý metadata media kết nối Cloudinary. |
| **Notification Service** | `8091` | Thông báo email khi ghi danh, thanh toán thành công, duyệt khóa học và nhắc lịch học. |
| **Analytics Service** | `8092` | Tổng hợp dữ liệu doanh thu, lượt ghi danh và hoạt động cho Dashboard. |
| **Review & Search** | `8093`–`8094` | Đánh giá khóa học và tìm kiếm chuyên sâu (tách riêng khi mở rộng tải). |

### Ngăn xếp công nghệ (Tech Stack)

| Thành phần | Công nghệ & Phiên bản |
| :--- | :--- |
| **Frontend** | Vue `3.5` (Composition API, `<script setup>`), TypeScript `5.9`, Vite `8.3`, Vue Router `4`, Pinia `3`, Bootstrap `5.3`, `lucide-vue-next`, ESLint `10` |
| **Backend** | Java `21`, Apache Maven (multi-module), Spring Boot `4.1.2`, Spring Cloud Gateway Server WebMVC (`2025.1.4`), Spring Security OAuth2 Resource Server, Spring Data JPA, Spring Validation, Spring Actuator |
| **API Documentation** | SpringDoc OpenAPI `3.2.0` (Swagger UI hợp nhất tại Gateway `/api/docs`) |
| **Database & Migration** | Oracle Database (`19c / 21c XE / 23ai`), Oracle JDBC `ojdbc11` (`23.26.4.0.0`), Flyway `12.4.0` (`flyway-maven-plugin` + `flyway-database-oracle`) |
| **Vận hành & Container** | Local JVM Runner (`backend/dev.ps1` + `services.json`), Docker Multi-stage Build (`backend/Dockerfile` dùng chung), Docker Compose V2 (`compose.yml` + `compose.oracle.yml`) |
| **Dịch vụ bên thứ ba** | Cloudinary (media), VNPay (thanh toán), OpenAI Responses API (AI Q&A), Zoom / Google Meet API (lớp học trực tuyến) |

---

## 4. Thiết kế Cơ sở dữ liệu (Oracle)

Lược đồ cơ sở dữ liệu Oracle được thiết kế đầy đủ tại [`docs/database/coursehub.dbml`](docs/database/coursehub.dbml) và quản lý phiên bản tập trung bằng **Flyway** tại [`backend/db-migration/src/main/resources/db/migration/V1__init_coursehub_schema.sql`](backend/db-migration/src/main/resources/db/migration/V1__init_coursehub_schema.sql), gồm **24 bảng** chia thành 5 nhóm nghiệp vụ:

| Nhóm nghiệp vụ | Số bảng | Các bảng chính |
| :--- | :---: | :--- |
| **Tài khoản** | 1 | `USER_ACCOUNT` (`IS_ADMIN`, `IS_TEACHER`, `STATUS`: `ACTIVE`/`BANNED`) |
| **Khóa học, Nội dung & Kiểm duyệt** | 8 | `CATEGORY`, `COURSE`, `COURSE_THUMBNAIL`, `COURSE_CATEGORY`, `CHAPTER`, `LESSON`, `LESSON_RESOURCE`, `COURSE_REVIEW` |
| **Đơn hàng, Thanh toán & Ghi danh** | 4 | `COURSE_ORDER`, `PAYMENT`, `PAYMENT_EVENT` (chống xử lý webhook lặp), `ENROLLMENT` |
| **Tiến độ học tập** | 1 | `LESSON_PROGRESS` |
| **Quiz & Lịch sử làm bài** | 10 | `QUIZ`, `QUESTION`, `QUESTION_OPTION`, `QUESTION_TEXT_ANSWER`, `QUESTION_NUMERIC_RULE`, `QUESTION_REORDER_ITEM`, `QUIZ_ATTEMPT`, `ATTEMPT_ANSWER`, `ATTEMPT_ANSWER_OPTION`, `ATTEMPT_REORDER_ITEM` |

**Chuẩn kỹ thuật Oracle áp dụng:**
- Tương thích đồng nhất từ **Oracle 19c, 21c XE đến 23ai**: tên bảng/cột chuẩn `UPPER_CASE`, kiểu cờ `NUMBER(1)` kèm ràng buộc `CHECK (... IN (0, 1))`, `VARCHAR2(... CHAR)` hỗ trợ tiếng Việt có dấu, khóa chính tự tăng `GENERATED BY DEFAULT AS IDENTITY` và 25 index tường minh cho khóa ngoại (`IX_*`).
- Toàn bộ thay đổi lược đồ đều thông qua migration có đánh số (`V1__...`, `V2__...`), các service đặt `spring.jpa.hibernate.ddl-auto=none` để Hibernate không tự ý chỉnh sửa cấu trúc bảng.

---

## 5. Cấu trúc Repository

```text
courseHub/
├── README.md                          # Tài liệu tổng quan toàn dự án (file này)
├── git_convention.pdf                 # Quy ước Git branch, commit và Pull Request
├── backend/
│   ├── pom.xml                        # Aggregator POM quản lý các module backend
│   ├── dev.ps1                        # Local JVM Runner: bật/tắt/build/log/migrate bằng 1 lệnh
│   ├── scripts/services.json          # Khai báo tập trung danh sách service, port & healthcheck
│   ├── Dockerfile                     # Multi-stage Dockerfile dùng chung (Spring Boot + Flyway)
│   ├── compose.yml                    # Docker Compose mặc định (kết nối Oracle local + tự migrate)
│   ├── compose.oracle.yml             # Overlay Docker Compose kèm container Oracle Free 23
│   ├── .env.example                   # Mẫu biến môi trường kết nối Oracle & tùy chỉnh port
│   ├── ENVIRONMENT_GUIDE.md           # Hướng dẫn chi tiết 2 cách chạy Backend (Local & Docker)
│   ├── README.md                      # Tài liệu kiến trúc và cấu hình Backend
│   ├── db-migration/                  # Module Flyway tập trung (V1__init_coursehub_schema.sql, migrate.ps1)
│   ├── api-gateway/                   # Spring Cloud Gateway WebMVC (:8000)
│   ├── auth/                          # Auth Service (:8081)
│   ├── users/                         # Users Service (:8082)
│   └── courses/                       # Courses Service (:8083)
├── frontend/
│   ├── package.json                   # Vue 3 + TypeScript + Vite + Pinia + Vue Router
│   ├── .env.example                   # Mẫu biến môi trường VITE_API_BASE_URL
│   ├── README.md                      # Hướng dẫn riêng cho Frontend
│   └── src/
│       ├── api/                       # HTTP client (fetch) & API wrappers
│       ├── dtos/                      # Hợp đồng JSON giao tiếp Backend
│       ├── mappers/                   # Ánh xạ DTO <-> Domain Model
│       ├── models/                    # Domain types (account, authSession, course, quiz)
│       ├── services/                  # Tầng nghiệp vụ ứng dụng & quản lý phiên
│       ├── stores/                    # Pinia setup stores theo domain
│       ├── router/                    # Phân tách route theo vai trò & Auth Guard
│       ├── views/                     # Giao diện theo phân hệ (auth, student, teacher, quiz)
│       ├── components/                # UI component tái sử dụng theo domain
│       └── styles/                    # Stylesheet dùng chung
└── docs/
    ├── database/coursehub.dbml        # Thiết kế ERD dạng DBML cho 24 bảng Oracle
    └── ai-context/                    # Tài liệu ngữ cảnh kỹ thuật chi tiết cho đội phát triển
```

---

## 6. Hướng dẫn cài đặt & Chạy nhanh

### Bước 1: Cấu hình biến môi trường

1. **Backend**: Copy `backend/.env.example` thành `backend/.env` và điền thông tin kết nối Oracle:
   ```properties
   SPRING_DATASOURCE_URL=jdbc:oracle:thin:@//localhost:1521/FREEPDB1
   SPRING_DATASOURCE_USERNAME=COURSEHUB
   SPRING_DATASOURCE_PASSWORD=<your_oracle_password>
   ```
2. **Frontend**: Copy `frontend/.env.example` thành `frontend/.env`:
   ```env
   VITE_API_BASE_URL=http://localhost:8000
   ```

### Bước 2: Khởi chạy Backend (chọn 1 trong 2 cách)

> Xem hướng dẫn đầy đủ, mẹo debug IDE và xử lý sự cố tại [`backend/ENVIRONMENT_GUIDE.md`](backend/ENVIRONMENT_GUIDE.md).

**Cách 1 — Local JVM Runner (nhẹ RAM, nhanh cho phát triển hằng ngày trên Windows, yêu cầu Java 21 + Oracle local):**
```powershell
cd backend
.\dev.ps1 up -Build -Migrate   # Lần đầu: chạy Flyway migrate, build JAR và khởi động tất cả service
.\dev.ps1 status               # Xem trạng thái & healthcheck các service
.\dev.ps1 down                 # Tắt sạch và giải phóng port
```

**Cách 2 — Docker Compose (tự động build & chạy Flyway `db-migrate`, yêu cầu Docker Desktop):**
```powershell
cd backend

# Dùng Oracle local đang chạy trên máy host (mặc định)
docker compose up -d --build

# Hoặc chạy kèm container Oracle Free 23 cho máy mới chưa cài Oracle
docker compose -f compose.yml -f compose.oracle.yml up -d --build

# Tắt và dọn container
docker compose down
```

- **Shared Swagger UI**: `http://localhost:8000/api/docs`
- **API Gateway Health**: `http://localhost:8000/actuator/health`

### Bước 3: Khởi chạy Frontend (yêu cầu Node.js `22.19+`)

```bash
cd frontend
npm install
npm run dev
```

Mở ứng dụng tại **`http://localhost:5173`**.

---

## 7. Kiểm thử & Kiểm tra chất lượng

### Backend
Chạy từ thư mục `backend/`:
```powershell
# Đóng gói toàn bộ các module
mvn -f pom.xml package -DskipTests

# Chạy bộ test API Gateway (routing, CORS, Swagger UI)
mvn -f api-gateway/pom.xml test

# Chạy bộ test Auth Service (validation, BCrypt, JWT, Refresh token, bảo mật)
mvn -f auth/pom.xml test
```

### Frontend
Chạy từ thư mục `frontend/`:
```bash
npm run lint        # Kiểm tra ESLint (JS + TypeScript + Vue)
npm run type-check  # Kiểm tra kiểu TypeScript với vue-tsc
npm run build       # Type-check và đóng gói bản production vào dist/
npm run preview     # Xem trước bản build production
```

---

## 8. Định hướng mở rộng & Tài liệu liên quan

### Định hướng mở rộng sau MVP
- **AI Q&A trích xuất từ tài liệu khóa học (RAG)** qua OpenAI File Search có trích dẫn nguồn bài học.
- **Đánh giá & nhận xét khóa học**, cấp **chứng chỉ hoàn thành**, mã giảm giá (**voucher**), **hoàn tiền** và quy trình **chi trả doanh thu (payout)** cho giảng viên.
- **Quay video trực tiếp trên trình duyệt** cho giảng viên và tích hợp CI/CD + triển khai đám mây.

### Tài liệu liên quan
- [`backend/ENVIRONMENT_GUIDE.md`](backend/ENVIRONMENT_GUIDE.md) — Hướng dẫn chi tiết vận hành Backend bằng Local JVM Runner và Docker Compose.
- [`backend/README.md`](backend/README.md) — Kiến trúc microservices, quy hoạch cổng và cấu hình API Gateway.
- [`backend/auth/README.md`](backend/auth/README.md) — Đặc tả hợp đồng HTTP, validation và luồng bảo mật của Auth Service.
- [`frontend/README.md`](frontend/README.md) — Cấu trúc mã nguồn và hướng dẫn phát triển Vue 3 SPA.
- [`docs/database/coursehub.dbml`](docs/database/coursehub.dbml) — Sơ đồ ERD Oracle (24 bảng).
- [`git_convention.pdf`](git_convention.pdf) — Quy ước nhánh Git, commit và Pull Request.
