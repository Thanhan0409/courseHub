# CourseHub — Nền tảng Quản lý và Học Khóa học Trực tuyến

**CourseHub** là nền tảng bán và học khóa học trực tuyến (*Online Course Platform*), hỗ trợ trọn vẹn vòng đời từ biên soạn khóa học, kiểm duyệt xuất bản, thanh toán & ghi danh, đến học tập, làm bài kiểm tra (quiz), hỏi đáp (Q&A / AI Q&A) và lịch học trực tuyến.

Repository này là một **monorepo** kết hợp **Spring Boot Microservices** (Java 21, Oracle Database) ở `backend/` và **Vue 3 TypeScript SPA** (Vite, Pinia, Vue Router) ở `frontend/`.

---

## Mục lục

- [1. Tổng quan sản phẩm & Vai trò người dùng](#1-tổng-quan-sản-phẩm--vai-trò-người-dùng)
- [2. Luồng nghiệp vụ & Quy tắc cốt lõi](#2-luồng-nghiệp-vụ--quy-tắc-cốt-lõi)
- [3. Kiến trúc hệ thống & Công nghệ](#3-kiến-trúc-hệ-thống--công-nghệ)
- [4. Trạng thái triển khai hiện tại](#4-trạng-thái-triển-khai-hiện-tại)
- [5. Cấu trúc thư mục Repository](#5-cấu-trúc-thư-mục-repository)
- [6. Thiết kế Cơ sở dữ liệu (Oracle)](#6-thiết-kế-cơ-sở-dữ-liệu-oracle)
- [7. Hướng dẫn cài đặt & Chạy cục bộ](#7-hướng-dẫn-cài-đặt--chạy-cục-bộ)
- [8. Kiểm thử & Kiểm tra chất lượng](#8-kiểm-thử--kiểm-tra-chất-lượng)
- [9. Lộ trình phát triển (Roadmap)](#9-lộ-trình-phát-triển-roadmap)
- [10. Quy ước & Tài liệu liên quan](#10-quy-ước--tài-liệu-liên-quan)

---

## 1. Tổng quan sản phẩm & Vai trò người dùng

| Vai trò | Chức năng chính |
| :--- | :--- |
| **Khách (Guest)** | Duyệt danh mục và danh sách khóa học; tìm kiếm, lọc theo chủ đề; xem giới thiệu, bài học xem thử, giá và thông tin giảng viên. |
| **Học viên (Student)** | Đăng ký/đăng nhập; ghi danh khóa học miễn phí hoặc mua khóa học trả phí; truy cập bài học đã được cấp quyền; tải tài liệu; hỏi giảng viên & AI Q&A; làm quiz; theo dõi tiến độ học và lịch học trực tuyến. |
| **Giảng viên (Teacher)** | Tạo và cập nhật khóa học; tổ chức chương/bài học; tải lên thumbnail, video và tài liệu; gửi khóa học đi kiểm duyệt; quản lý học viên; tạo lịch học online; xem dashboard doanh thu gộp và lượt ghi danh. |
| **Quản trị viên (Admin)** | Quản lý tài khoản và danh mục; duyệt, từ chối (kèm lý do), ẩn hoặc gỡ khóa học; theo dõi lịch sử kiểm duyệt và số liệu vận hành. |

> **Phạm vi MVP**: Tập trung hoàn thiện luồng đầu-cuối từ tạo khóa học, kiểm duyệt, thanh toán VNPay / ghi danh miễn phí, học tập, quiz, Q&A + AI Q&A cơ bản, lịch học Zoom/Google Meet đến dashboard doanh thu. Các tính năng như *đánh giá khóa học, quay video trong trình duyệt, AI Q&A tìm kiếm tài liệu (RAG), voucher, chứng chỉ, họp video nội bộ* và *chi trả doanh thu (payout)* cho giảng viên được xếp vào giai đoạn mở rộng.

---

## 2. Luồng nghiệp vụ & Quy tắc cốt lõi

1. **Khám phá & Kiểm duyệt xuất bản khóa học**
   - Vòng đời trạng thái khóa học: `DRAFT` (Nháp) → `PENDING` (Chờ duyệt) → `PUBLISHED` (Đã xuất bản) hoặc `REJECTED` (Bị từ chối) → `HIDDEN` (Đã ẩn).
   - Admin bắt buộc duyệt trước khi công khai và lưu lịch sử duyệt (người duyệt, thời điểm, lý do).
2. **Thanh toán & Ghi danh (Idempotent)**
   - Khóa học miễn phí: bỏ qua cổng thanh toán và tạo `ENROLLMENT` trực tiếp.
   - Khóa học trả phí: tạo `COURSE_ORDER` (`PENDING_PAYMENT`) → chuyển hướng sang **VNPay** qua payment adapter.
   - Quyền học chỉ được cấp sau khi backend xác minh callback/IPN (chữ ký, số tiền, mã đơn, trạng thái giao dịch) trong cùng transaction và lưu `PAYMENT_EVENT` chống xử lý lặp.
3. **Học tập, Tiến độ & Quiz**
   - Học viên chỉ truy cập nội dung trả phí khi có ghi danh hợp lệ (ngoại trừ các bài cho phép xem thử).
   - Lưu tiến độ theo từng bài (`LESSON_PROGRESS`) và chấm điểm tự động, lưu lịch sử làm bài quiz (`QUIZ_ATTEMPT`).
4. **Q&A & Lớp học trực tuyến**
   - Hỗ trợ Q&A giữa học viên – giảng viên và AI Q&A cơ bản qua OpenAI API (gắn nhãn rõ câu trả lời từ AI).
   - Tạo phòng học online qua API (Zoom / Google Meet) hoặc nhập link thủ công; học viên tham gia trên nền tảng ngoài.
5. **Bảo mật & Phân quyền**
   - Mọi kiểm tra quyền truy cập, quyền sở hữu khóa học và ghi danh đều được thực thi tại backend (không chỉ ẩn nút ở frontend).
   - Không lưu binary video/tài liệu trong Oracle Database và không lưu khóa bí mật nhà cung cấp trong mã nguồn frontend.

---

## 3. Kiến trúc hệ thống & Công nghệ

> **Ghi chú về tiến hóa kiến trúc**: Bản kế hoạch sản phẩm ban đầu đề xuất triển khai backend theo *Modular Monolith* trên Spring Boot. Trong quá trình phát triển thực tế tại repository này, backend đã được tổ chức theo hướng **Microservices** với **API Gateway** đứng trước các service độc lập (`api-gateway`, `auth`, `users`, `courses`), trong khi vẫn giữ nguyên toàn bộ nghiệp vụ, vai trò và stack cốt lõi (Vue 3 + Pinia, Java 21 + Spring Boot, Oracle Database).

### Sơ đồ kiến trúc hiện tại

```mermaid
flowchart TB
    Browser["Frontend SPA - Vue 3 + TypeScript + Pinia (http://localhost:5173)"]

    subgraph Backend ["Backend Microservices (Java 21 / Spring Boot 4.1.2)"]
        GW["API Gateway (:8000) - Spring Cloud Gateway WebMVC, CORS, Swagger /api/docs"]
        AUTH["Auth Service (:8081) - RS256 JWT + Rotating Refresh Token (in-memory)"]
        USERS["Users Service (:8082) - Scaffold"]
        COURSES["Courses Service (:8083) - Scaffold"]
    end

    ORACLE[("Oracle Database (ojdbc11) - Schema 24 bảng")]

    Browser -- "HTTP/JSON + Bearer JWT" --> GW
    GW -- "/api/auth/**" --> AUTH
    GW -- "/api/users/**" --> USERS
    GW -- "/api/courses/**" --> COURSES

    AUTH -. "Datasource cấu hình sẵn" .-> ORACLE
    USERS -. "Datasource cấu hình sẵn" .-> ORACLE
    COURSES -. "Datasource cấu hình sẵn" .-> ORACLE
```

### Công nghệ đã tích hợp trong Repository

| Thành phần | Công nghệ & Phiên bản |
| :--- | :--- |
| **Frontend** | Vue `3.5`, TypeScript `5.9`, Vite `8.3`, Vue Router `4`, Pinia `3`, Bootstrap `5.3`, `lucide-vue-next`, ESLint `10` |
| **Backend Runtime & Build** | Java `21`, Apache Maven (multi-module + wrapper `mvnw` / `mvnw.cmd`) |
| **Backend Framework** | Spring Boot `4.1.2`, Spring Cloud Gateway Server WebMVC (`2025.1.4`), Spring Security OAuth2 Resource Server, Spring Validation, Spring Actuator |
| **API Docs** | SpringDoc OpenAPI `3.2.0` (Swagger UI tập trung tại Gateway `/api/docs`) |
| **Database & Persistence** | Oracle Database, Oracle JDBC `ojdbc11` (`23.26.4.0.0`), Spring Data JPA (Hibernate), PL/SQL Developer |
| **Tích hợp dự kiến (MVP)** | **Cloudinary** (video/ảnh/tài liệu), **VNPay** (thanh toán), **Zoom / Google Meet API** (lớp học online), **OpenAI Responses API** (AI Q&A), **Flyway** (migration Oracle) |

---

## 4. Trạng thái triển khai hiện tại

### 4.1 Backend Services

| Module | Port mặc định | Đường dẫn Gateway | Trạng thái | Chi tiết |
| :--- | :---: | :--- | :--- | :--- |
| `backend/api-gateway` | `8000` | Entry point | ✅ Đã triển khai | Reverse proxy giữ nguyên path/query/method/body, CORS cho `:5173`, Swagger UI tổng hợp tại `/api/docs`, `/actuator/health`, có integration test. *(Chưa kiểm tra JWT tại Gateway)* |
| `backend/auth` | `8081` | `/api/auth/**` | ✅ Đã triển khai (in-memory) | Đầy đủ 6 API luồng email-first, BCrypt, RS256 JWT (15 phút), opaque refresh token xoay vòng (7 ngày, lưu SHA-256), chuẩn lỗi `ApiError`. *(Chưa lưu xuống Oracle, chưa có claim role RBAC)* |
| `backend/users` | `8082` | `/api/users/**` | 🚧 Scaffold | Khung Spring Boot, OpenAPI, cấu hình Oracle datasource. Chưa có controller/entity nghiệp vụ. |
| `backend/courses` | `8083` | `/api/courses/**` | 🚧 Scaffold | Khung Spring Boot, OpenAPI, cấu hình Oracle datasource. Chưa có controller/entity nghiệp vụ. |
| Các service mở rộng | `8084`–`8094` | *(Quy hoạch)* | 📋 Kế hoạch | `Content`, `Enrollment`, `Payment`, `Learning`, `Q&A`, `Live Class`, `Media`, `Notification`, `Analytics`, `Review`, `Search`. |

#### API Auth đã triển khai (`/api/auth`)

| Method | Endpoint | Xác thực | Mô tả |
| :--- | :--- | :---: | :--- |
| `POST` | `/api/auth/check-email` | Công khai | Kiểm tra email đã tồn tại hay chưa (`nextStep`: `LOGIN` hoặc `REGISTER`) |
| `POST` | `/api/auth/register` | Công khai | Đăng ký tài khoản mới và tự động đăng nhập (`201 Created` + cặp token) |
| `POST` | `/api/auth/login` | Công khai | Đăng nhập bằng email & mật khẩu (`200 OK` + cặp token) |
| `POST` | `/api/auth/refresh` | Công khai | Đổi refresh token lấy cặp token mới; thu hồi token cũ ngay lập tức |
| `POST` | `/api/auth/logout` | Công khai | Thu hồi refresh token (idempotent, `204 No Content`) |
| `GET` | `/api/auth/me` | Bearer JWT | Trả về thông tin tài khoản hiện tại (`AccountResponse`) |

### 4.2 Frontend Routes & Tính năng

| Khu vực / Route | Trạng thái | Chi tiết |
| :--- | :--- | :--- |
| `/auth` | ✅ Tích hợp live API | Luồng nhập email trước 3 bước (`check-email` → `login`/`register`), validate tương thích backend (hỗ trợ tiếng Việt, giới hạn 72 byte UTF-8), tự động refresh token trước khi hết hạn 60s, đồng bộ phiên đa tab (Web Locks API + `storage` event). *(Google OAuth & Quên mật khẩu đang là UI preview)* |
| `/student/overview` | ✅ Bảo vệ bởi Auth Guard | Trang tổng quan học viên sau đăng nhập, đăng xuất; hộp thoại *"Đăng ký trở thành giảng viên"* là UI preview. |
| `/teacher/courses`, `/teacher/courses/:courseId`, `/teacher/courses/:courseId/lessons/:lessonId` | 🚧 UI Preview (Mock) | **Teacher Studio**: danh sách khóa học (tìm kiếm tiếng Việt, lọc trạng thái, sắp xếp, phân trang, KPI, gửi duyệt/ẩn), chi tiết khóa học (tổng quan, giáo trình, học viên), chi tiết bài học (video, tài liệu, bình luận, trình tạo quiz). Dùng dữ liệu mẫu cục bộ (`meta.mockPreview: true`). |
| `/quiz`, `/quiz/ai-generator`, `/quiz/editor/:quizId`, `/quiz/:quizId`, `/quiz/:quizId/lobby`, `/quiz/:quizId/play` | 🚧 UI Preview (Mock) | **Quiz Studio & Player**: khám phá quiz, tham gia bằng mã PIN, trình biên tập 8 loại slide câu hỏi, tạo quiz từ AI/PDF, phòng chờ và chơi quiz trực tiếp. Dùng dữ liệu mẫu cục bộ (`meta.mockPreview: true`). |
| `/` | 🚧 Trang khởi tạo | Trang chào mừng điều hướng nhanh tới Auth, Quiz và Teacher Studio. |

---

## 5. Cấu trúc thư mục Repository

```text
courseHub/
├── README.md                          # Tài liệu tổng quan toàn dự án (file này)
├── git_convention.pdf                 # Quy ước Git branch, commit và Pull Request
├── backend/
│   ├── pom.xml                        # Aggregator POM cho các module backend
│   ├── CourseHubDB.sql                # Script DDL Oracle (24 bảng + index + khóa ngoại)
│   ├── README.md                      # Tài liệu kiến trúc và vận hành backend
│   ├── api-gateway/                   # Spring Cloud Gateway WebMVC (:8000)
│   ├── auth/                          # Auth Service (:8081) + backend/auth/README.md
│   ├── users/                         # Users Service scaffold (:8082)
│   └── courses/                       # Courses Service scaffold (:8083)
├── frontend/
│   ├── package.json                   # Vue 3 + TypeScript + Vite + Pinia + Vue Router
│   ├── .env.example                   # Mẫu biến môi trường VITE_API_BASE_URL
│   ├── README.md                      # Hướng dẫn riêng cho frontend
│   └── src/
│       ├── api/                       # httpClient (fetch) & API wrappers (authApi)
│       ├── dtos/                      # Hợp đồng JSON giao tiếp backend
│       ├── mappers/                   # Ánh xạ DTO <-> Domain Model
│       ├── models/                    # Domain types (account, authSession, course, quiz)
│       ├── services/                  # Tầng ứng dụng (authService, sessionService)
│       ├── stores/                    # Pinia setup stores (auth, teacherCourses, quiz)
│       ├── router/                    # Phân tách route theo domain + auth guard
│       ├── views/                     # Trang theo vai trò (auth, student, teacher, quiz)
│       ├── components/                # UI component tái sử dụng theo domain
│       ├── data/                      # Dữ liệu mẫu cho Teacher Studio & Quiz preview
│       └── styles/                    # Stylesheet dùng chung cho Teacher & Quiz
└── docs/
    ├── database/
    │   └── coursehub.dbml             # Thiết kế ERD dạng DBML cho 24 bảng Oracle
    └── ai-context/                    # Tài liệu kiến trúc, API, DB & coding conventions
```

---

## 6. Thiết kế Cơ sở dữ liệu (Oracle)

Lược đồ cơ sở dữ liệu Oracle được định nghĩa đầy đủ tại [`docs/database/coursehub.dbml`](docs/database/coursehub.dbml) và script DDL tương ứng tại [`backend/CourseHubDB.sql`](backend/CourseHubDB.sql), gồm **24 bảng** chia theo 5 nhóm nghiệp vụ:

| Nhóm nghiệp vụ | Các bảng chính |
| :--- | :--- |
| **Tài khoản** | `USER_ACCOUNT` (`is_admin`, `is_teacher`, `status`: `ACTIVE`/`BANNED`) |
| **Khóa học & Nội dung** | `COURSE`, `COURSE_THUMBNAIL`, `CATEGORY`, `COURSE_CATEGORY`, `CHAPTER`, `LESSON`, `LESSON_RESOURCE`, `COURSE_REVIEW` |
| **Đơn hàng, Thanh toán & Ghi danh** | `COURSE_ORDER`, `PAYMENT`, `PAYMENT_EVENT` (chống xử lý callback lặp), `ENROLLMENT` |
| **Tiến độ học tập** | `LESSON_PROGRESS` |
| **Quiz & Bài làm** | `QUIZ`, `QUESTION` (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `REORDER`, `NUMERIC`), `QUESTION_OPTION`, `QUESTION_TEXT_ANSWER`, `QUESTION_NUMERIC_RULE`, `QUESTION_REORDER_ITEM`, `QUIZ_ATTEMPT`, `ATTEMPT_ANSWER`, `ATTEMPT_ANSWER_OPTION`, `ATTEMPT_REORDER_ITEM` |

> **Lưu ý hiện tại**: `auth`, `users` và `courses` đã khai báo `spring-boot-starter-data-jpa` cùng driver `ojdbc11` và đọc cấu hình Oracle từ `backend/.env`, tuy nhiên **chưa tạo JPA `@Entity` / `JpaRepository` và chưa tích hợp Flyway migration** trong mã nguồn Java. Khi chạy `auth`, dữ liệu tài khoản và refresh token hiện được lưu trong bộ nhớ (`InMemoryAccountRepository`) và sẽ reset khi khởi động lại service.

---

## 7. Hướng dẫn cài đặt & Chạy cục bộ

### Yêu cầu môi trường

- **Java 21** (JDK 21)
- **Maven** (có thể dùng Maven Wrapper `mvnw.cmd` / `./mvnw` đi kèm từng service, hoặc Maven cài sẵn trong hệ thống)
- **Node.js `22.19+`** (khuyến nghị Node 22 LTS) và **npm**
- **Oracle Database** (đang chạy và có thể kết nối bằng tài khoản ứng dụng; có thể nạp schema từ `backend/CourseHubDB.sql`)

### Bước 1: Cấu hình biến môi trường

**Backend** — Tạo file `backend/.env` *(đã nằm trong `.gitignore`, không commit file chứa mật khẩu thật)*:

```properties
SPRING_DATASOURCE_URL=jdbc:oracle:thin:@//localhost:1521/FREEPDB1
SPRING_DATASOURCE_USERNAME=COURSEHUB
SPRING_DATASOURCE_PASSWORD=<your_oracle_password>
```

> Vì `spring-boot-starter-data-jpa` đã có trong classpath của `auth`, `users` và `courses`, Spring Boot yêu cầu datasource Oracle khả dụng khi khởi động các service này.

**Frontend** — Tạo file `frontend/.env` từ `frontend/.env.example`:

```env
VITE_API_BASE_URL=http://localhost:8000
```

### Bước 2: Khởi chạy Backend

Mở từng terminal tại thư mục `backend/` và khởi động các service (nên chạy `auth` trước rồi chạy `api-gateway`; chỉ cần `auth` + `api-gateway` để dùng luồng đăng nhập/đăng ký):

```powershell
# Terminal 1 - Auth Service (mặc định :8081)
.\auth\mvnw.cmd -f auth/pom.xml spring-boot:run

# Terminal 2 - Users Service (mặc định :8082, tùy chọn)
.\users\mvnw.cmd -f users/pom.xml spring-boot:run

# Terminal 3 - Courses Service (mặc định :8083, tùy chọn)
.\courses\mvnw.cmd -f courses/pom.xml spring-boot:run

# Terminal 4 - API Gateway (mặc định :8000)
.\api-gateway\mvnw.cmd -f api-gateway/pom.xml spring-boot:run
```

> Nếu `mvnw.cmd` trên Windows báo lỗi `Cannot index into a null array`, hãy thay `.\<service>\mvnw.cmd` bằng lệnh `mvn` đã cài sẵn.

- **Swagger UI tập trung**: `http://localhost:8000/api/docs`
- **Gateway Health Check**: `http://localhost:8000/actuator/health`
- **Tùy chỉnh port / upstream**: hỗ trợ biến môi trường `GATEWAY_PORT`, `AUTH_PORT`, `USERS_PORT`, `COURSES_PORT` và `AUTH_SERVICE_URL`, `USERS_SERVICE_URL`, `COURSES_SERVICE_URL`.

### Bước 3: Khởi chạy Frontend

Từ thư mục `frontend/`:

```bash
npm install
npm run dev
```

Mở trình duyệt tại `http://localhost:5173`.

- Luồng đăng nhập / đăng ký (kết nối live Backend): `http://localhost:5173/auth`
- Teacher Studio (UI preview): `http://localhost:5173/teacher/courses`
- Quiz Studio & Player (UI preview): `http://localhost:5173/quiz`

---

## 8. Kiểm thử & Kiểm tra chất lượng

### Backend

Chạy từ thư mục `backend/`:

```powershell
# Build toàn bộ 4 module (bỏ qua test cần DB)
.\api-gateway\mvnw.cmd -f pom.xml package -DskipTests

# Chạy test routing, CORS và Swagger của API Gateway (dùng fake upstream nội bộ)
.\api-gateway\mvnw.cmd -f api-gateway/pom.xml test

# Chạy test Auth (validation, BCrypt, đăng ký đồng thời, JWT, /me; cần datasource hợp lệ)
.\auth\mvnw.cmd -f auth/pom.xml test
```

### Frontend

Chạy từ thư mục `frontend/`:

```bash
npm run lint        # Kiểm tra ESLint (JS + TypeScript + Vue)
npm run type-check  # Kiểm tra kiểu TypeScript với vue-tsc
npm run build       # Type-check và build production vào dist/
npm run preview     # Xem trước bản build production
```

---

## 9. Lộ trình phát triển (Roadmap)

Dựa trên kế hoạch sản phẩm và tiến độ hiện tại trong repository:

- [x] **Giai đoạn 1 (Nền tảng — đang hoàn thiện)**: Thiết lập Vue 3 + TypeScript + Pinia + Vue Router; thiết lập API Gateway, Auth, Users, Courses; hoàn thiện luồng Auth + JWT/Refresh token end-to-end; thiết kế schema Oracle (`coursehub.dbml` / `CourseHubDB.sql`).
  - *Còn lại*: Chuyển Auth sang lưu trữ bền vững trên Oracle + Flyway, khóa RSA bền vững / JWKS, bổ sung vai trò RBAC (`STUDENT`/`TEACHER`/`ADMIN`) trong JWT và xác thực JWT tại Gateway/downstream.
- [ ] **Giai đoạn 2 (Khóa học & Kiểm duyệt)**: Hoàn thiện API `users` và `courses`, upload media qua Cloudinary (`IMediaStorageService`), luồng giảng viên tạo/sửa khóa học + chương/bài, luồng Admin duyệt/từ chối/ẩn khóa học; kết nối Teacher Studio với API thật.
- [ ] **Giai đoạn 3 (Thanh toán & Ghi danh)**: Tích hợp VNPay sandbox qua payment adapter, ghi danh miễn phí, xác minh IPN/callback an toàn chống lặp (`PAYMENT_EVENT`), kích hoạt `ENROLLMENT` trong cùng transaction trên Oracle.
- [ ] **Giai đoạn 4 (Học tập, Quiz & Q&A)**: Trang học bài có kiểm tra quyền ghi danh, lưu tiến độ `LESSON_PROGRESS`, kết nối Quiz Studio & Player với backend chấm điểm, Q&A với giảng viên và AI Q&A cơ bản qua OpenAI Responses API.
- [ ] **Giai đoạn 5 (Lớp học trực tuyến & Dashboard)**: Tích hợp API tạo phòng Zoom hoặc Google Meet (kèm fallback nhập link thủ công), quản lý danh sách học viên, dashboard doanh thu gộp & lượt ghi danh cho giảng viên và số liệu vận hành cho Admin.
- [ ] **Giai đoạn 6 (Hoàn thiện & Triển khai)**: Kiểm thử tích hợp toàn luồng trên Oracle, hoàn thiện Docker/CI, dữ liệu demo và tài liệu vận hành.
- [ ] **Giai đoạn 7 (Mở rộng sau MVP)**: AI Q&A truy xuất tài liệu khóa học có trích nguồn (OpenAI File Search / RAG), quay video trực tiếp trên trình duyệt, đánh giá/nhận xét khóa học, chứng chỉ, voucher và hoàn tiền.

---

## 10. Quy ước & Tài liệu liên quan

- **Quy ước Git**: Xem [`git_convention.pdf`](git_convention.pdf) (nhánh gốc `develop`, phân loại `feat/`, `bugfix/`, `hotfix/`, `docs/`, `chore/` và quy tắc đặt tên commit/PR).
- **Tài liệu từng phân hệ**:
  - [`backend/README.md`](backend/README.md) — Kiến trúc microservices, cổng dịch vụ và cấu hình Gateway.
  - [`backend/auth/README.md`](backend/auth/README.md) — Chi tiết hợp đồng HTTP, validation và ví dụ kiểm thử Auth API.
  - [`frontend/README.md`](frontend/README.md) — Hướng dẫn chạy và cấu trúc mã nguồn Vue 3.
- **Tài liệu thiết kế & Ngữ cảnh kỹ thuật**:
  - [`docs/database/coursehub.dbml`](docs/database/coursehub.dbml) & [`backend/CourseHubDB.sql`](backend/CourseHubDB.sql) — Lược đồ cơ sở dữ liệu Oracle.
  - [`docs/ai-context/project-overview.md`](docs/ai-context/project-overview.md) — Tổng quan kỹ thuật dự án.
  - [`docs/ai-context/architecture.md`](docs/ai-context/architecture.md) — Phân tích kiến trúc hệ thống.
  - [`docs/ai-context/backend-architecture.md`](docs/ai-context/backend-architecture.md) — Chi tiết từng service backend.
  - [`docs/ai-context/frontend-architecture.md`](docs/ai-context/frontend-architecture.md) — Chi tiết phân tầng frontend.
  - [`docs/ai-context/api-conventions.md`](docs/ai-context/api-conventions.md) — Quy ước API, DTO và mã lỗi.
  - [`docs/ai-context/coding-conventions.md`](docs/ai-context/coding-conventions.md) — Quy ước code, validation và kiểm thử.
