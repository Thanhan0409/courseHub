# Auth: luồng nhập email trước

## Luồng nghiệp vụ

1. Frontend gửi email tới `POST /api/auth/check-email`.
2. Backend trả `nextStep: LOGIN` nếu đã có tài khoản, hoặc `REGISTER` nếu chưa có.
3. Frontend hiển thị form mật khẩu để đăng nhập, hoặc form họ tên và mật khẩu để đăng ký.
4. Cả đăng ký và đăng nhập thành công đều trả JWT; đăng ký xong được đăng nhập ngay.

Backend không chuyển trang: frontend đọc `nextStep` để chọn form. Check-email chỉ
đọc dữ liệu, không tạo tài khoản hay session. Login/register vẫn kiểm tra dữ liệu
hiện tại và có thể gọi trực tiếp mà không cần gọi check-email trước.

## Chạy ứng dụng và test

Dùng Java 21, chạy từ thư mục backend:

```powershell
.\auth\mvnw.cmd -f auth/pom.xml spring-boot:run
.\auth\mvnw.cmd -f auth/pom.xml clean test
```

Hai lệnh trên được chạy riêng; test không yêu cầu chạy server trước. Nếu Windows
Wrapper lỗi `Cannot index into a null array`, dùng Maven đã cài hoặc bản có trong
cache Wrapper (nếu có):

```powershell
$mavenExecutable = Get-ChildItem -LiteralPath "$env:USERPROFILE/.m2/wrapper/dists" -Recurse -Filter mvn.cmd |
    Select-Object -First 1 -ExpandProperty FullName
& $mavenExecutable "-Dmaven.repo.local=$env:USERPROFILE/.m2/repository" -f auth/pom.xml spring-boot:run
# Dừng server hoặc mở terminal khác để chạy test:
& $mavenExecutable "-Dmaven.repo.local=$env:USERPROFILE/.m2/repository" -f auth/pom.xml clean test
```

Auth chạy mặc định tại `http://localhost:8081`. Nếu Gateway đang chạy, có thể gọi
cùng đường dẫn qua `http://localhost:8000`; không cần chạy Users/Courses để dùng Auth.
Swagger chung tại Gateway và logout là những bước riêng, chưa được cấu hình ở đây.

## Hợp đồng HTTP

Các POST dùng `Content-Type: application/json` và không cần đăng nhập.

| Endpoint | Request | Thành công |
| --- | --- | --- |
| `POST /api/auth/check-email` | `email` | `200`: `email`, `nextStep` (`LOGIN` hoặc `REGISTER`) |
| `POST /api/auth/register` | `email`, `firstName`, `lastName`, `password` | `201`: `AuthResponse` |
| `POST /api/auth/login` | `email`, `password` | `200`: `AuthResponse` |
| `GET /api/auth/me` | Header `Authorization: Bearer <token>` | `200`: `AccountResponse` |

Ví dụ request đăng ký:

```json
{
  "email": "student@example.com",
  "firstName": "An",
  "lastName": "Nguyễn",
  "password": "LearnSpring123!"
}
```

`AuthResponse` có cấu trúc (token và id dưới đây chỉ là minh họa):

```json
{
  "accessToken": "<signed-jwt>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "account": {
    "id": "1a5150aa-dad8-4d19-a6e7-848f938503cb",
    "email": "student@example.com",
    "firstName": "An",
    "lastName": "Nguyễn"
  }
}
```

`AccountResponse` chính là object `account` ở trên; `/me` không trả thêm token.
Contract đăng ký đã thay đổi: họ tên trở thành bắt buộc, thông tin tài khoản nằm
trong `account`, và response có token để dùng ngay.

### Validation và lỗi

- Email: bắt buộc, trim, chuyển chữ thường theo `Locale.ROOT`, đúng định dạng và tối đa 254 ký tự.
- `firstName`, `lastName`: bắt buộc, trim, không được trống và tối đa 100 ký tự; hỗ trợ tiếng Việt.
- Mật khẩu đăng ký: không được trống, tối thiểu 8 ký tự, có ít nhất một chữ hoa
  và một ký tự đặc biệt (dấu câu hoặc ký hiệu), tối đa 72 byte UTF-8.
  Mật khẩu đăng nhập cũng không được trống và không vượt 72 byte. Không trim mật khẩu.
- Repository lưu BCrypt hash; response và JWT không chứa mật khẩu hoặc hash.

Lỗi có cùng cấu trúc `status`, `code`, `message`, `fieldErrors`:

| HTTP | Code | Ý nghĩa |
| --- | --- | --- |
| `400` | `VALIDATION_FAILED` | Thiếu hoặc sai dữ liệu; `fieldErrors` chỉ ra các trường lỗi |
| `400` | `INVALID_JSON` | JSON không đọc được hoặc thiếu body |
| `409` | `EMAIL_ALREADY_EXISTS` | Email đã được đăng ký; kể cả được tạo sau lần check-email |
| `401` | `INVALID_CREDENTIALS` | Sai email/mật khẩu, hoặc token không trỏ tới tài khoản hiện có khi gọi `/me` |
| `401` | `UNAUTHORIZED` | Endpoint cần xác thực nhưng token thiếu, hỏng, hết hạn hoặc sai issuer |
| `403` | `FORBIDDEN` | Không có quyền truy cập |

Đăng nhập sai email và sai mật khẩu có cùng thông báo. Tuy nhiên check-email chủ
động trả việc tài khoản đã tồn tại hay chưa theo yêu cầu của luồng giao diện.
Chưa có OTP xác minh quyền sở hữu email.

## Thử luồng từ PowerShell

Khởi động Auth trước. Dùng email mới mỗi lần muốn tạo tài khoản mới:

```powershell
$baseUrl = 'http://localhost:8081/api/auth' # Đổi cổng thành 8000 khi dùng Gateway
$email = "student-$([guid]::NewGuid())@example.com"
$emailBody = @{ email = $email } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$baseUrl/check-email" -ContentType 'application/json' -Body $emailBody

$registerBody = @{ email = $email; firstName = 'An'; lastName = 'Nguyen'; password = 'LearnSpring123!' } | ConvertTo-Json
$auth = Invoke-RestMethod -Method Post -Uri "$baseUrl/register" -ContentType 'application/json' -Body $registerBody
Invoke-RestMethod -Uri "$baseUrl/me" -Headers @{ Authorization = "Bearer $($auth.accessToken)" }

Invoke-RestMethod -Method Post -Uri "$baseUrl/check-email" -ContentType 'application/json' -Body $emailBody
$loginBody = @{ email = $email; password = 'LearnSpring123!' } | ConvertTo-Json
$auth = Invoke-RestMethod -Method Post -Uri "$baseUrl/login" -ContentType 'application/json' -Body $loginBody
Invoke-RestMethod -Uri "$baseUrl/me" -Headers @{ Authorization = "Bearer $($auth.accessToken)" }
```

Hai lần check-email lần lượt trả `REGISTER`, `LOGIN`. Cả hai lần gọi `/me` đều
trả cùng tài khoản. Gọi `/me` không có header token sẽ trả `401`.

## Tổ chức code và luồng request

- `controller`: `AuthController` nhận HTTP, dùng `@Valid` và gọi Service.
- `dto`: dữ liệu đầu vào/đầu ra; constructor request chuẩn hóa email/họ tên trước validation.
- `service`: `AuthService` kiểm tra tài khoản và mật khẩu; `JwtService` phát JWT.
- `repository`: interface `AccountRepository` và bản triển khai bộ nhớ `InMemoryAccountRepository`.
- `model`: `Account`, dữ liệu nội bộ gồm cả password hash.
- `exception`: exception nghiệp vụ và `AuthExceptionHandler` chuyển lỗi sang JSON.
- `config`: `SecurityConfig` cấu hình endpoint và Bearer authentication; `JwtConfig` tạo khóa và encoder/decoder.

Request đi qua Spring Security → Controller → Service → Repository. Khi đăng ký
hoặc đăng nhập thành công, Service gọi JwtService rồi Controller trả AuthResponse.
Với `/me`, Spring Security xác minh token trước khi Controller nhận `Jwt`; Service
tra tài khoản theo `sub` (account ID) và trả DTO không chứa password hash.
Constructor injection để Spring truyền đúng dependency vào từng class.

ConcurrentHashMap với `putIfAbsent` đảm bảo chỉ một tài khoản được tạo cho mỗi
email, kể cả đăng ký đồng thời. Không tự đăng nhập khi đăng ký bị trùng.

JWT dùng RS256, có issuer `coursehub-auth`, account ID trong `sub`, `iat`, `exp`,
`jti`; hạn 15 phút, không có refresh token. `Clock` được inject để kiểm thử thời
gian; test token hết hạn không cần sleep. Không dùng HTTP Basic, session hay cookie
để xác thực; mọi request được bảo vệ đều cần Bearer token.

Tài khoản bắt đầu rỗng, dữ liệu và khóa RSA chỉ nằm trong bộ nhớ của một Auth
instance. Restart làm mất tài khoản và thay khóa, nên token cũ không còn hợp lệ.
Chưa có database, Users Service integration hoặc xác thực JWT tại Gateway/Users/Courses.

## Test tự động

- `RegistrationTests`: validation, chuẩn hóa email/họ tên, BCrypt, giới hạn byte,
  email trùng và check-email không tạo tài khoản.
- `AuthFlowTests`: toàn bộ luồng HTTP, tự đăng nhập sau đăng ký, đăng nhập đúng/sai,
  đăng ký đồng thời, token thiếu/hỏng/hết hạn/sai issuer/chưa đến hạn sử dụng và `/me`.
- `InMemoryAccountRepositoryTests`: nhiều tác vụ đồng thời không ghi đè cùng email.
- `AuthApplicationTests`: Spring context khởi động được.
