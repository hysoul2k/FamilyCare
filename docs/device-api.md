# Hợp đồng liên kết app quản lý và app trẻ

## Bản cập nhật 23/11/2026 dành cho nhóm làm hai app riêng

App quản lý là web `/`, Android module `parent`, và web app iPhone thêm từ Safari. App Android trẻ nằm trong module `app`, bản 0.2.0 mở rộng đủ luồng native; nếu phát triển client riêng vẫn dùng cùng HTTP API bên dưới. Hướng dẫn tương tác nằm tại `/integration`, hướng dẫn quản lý tại `/guide`, APK tải tại `/install`.

`POST /api/pairing` (session người quản lý, body `{childId}`) hiện trả:

```json
{
  "code": "ABCD2345EFGH",
  "pairingId": "sha256-cua-ma-ghep",
  "expiresAt": 1795400000000,
  "serverUrl": "https://family.example",
  "enrollUrl": "https://family.example/api/device/enroll"
}
```

Ví dụ trên chỉ mô tả cấu trúc, không phải mã hoạt động. Mã mới có 12 ký tự từ bảng chữ cái `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`, ngẫu nhiên bằng crypto, dùng một lần, hết hạn sau 10 phút. Server chấp nhận chữ thường, khoảng trắng và các dấu gạch phân nhóm khi nhập mã. Mã hex 64 ký tự được cấp trước đó vẫn dùng được nếu chưa hết hạn/đã dùng. Chỉ lưu hash của mã trong database. `pairingId` là mã đối chiếu để dashboard xác nhận chính xác thiết bị dùng mã vừa cấp; app trẻ em không cần gửi trường này.

Ghép bằng `POST /api/device/enroll` với `{code,name,platform:"Android"}`. HTTP 201 trả `{deviceId,token,policy,serverTime}`. `token` là credential dài hạn của riêng thiết bị, không phải mã ghép. Lưu token bằng Android Keystore/secure storage. Sau đó dùng `Authorization: Bearer <token>` trên mọi endpoint thiết bị. Không dùng session ba mẹ trong app trẻ; không đưa khóa Supabase/service role/data key vào client.

Giới hạn ghép: tối đa 10 lần gọi/phút cho một nguồn IP được backend tin cậy. Request thứ 11 trả 429, đợi ít nhất một phút. Local không tin header IP tự khai nên dùng chung một bucket; production Cloudflare dùng IP do proxy cung cấp. Mã không đúng định dạng trả 400, mã hết hạn/không tồn tại/đã dùng trả 409. Throttle tính cả dữ liệu sai cấu trúc và lần ghép thành công.

Luồng đồng bộ tối thiểu cho bạn làm app trẻ:

1. Ghép và lưu credential an toàn; không ghi token vào log.
2. Gửi heartbeat với capabilities thật. `appliedPolicyVersion` chỉ gửi sau khi đã áp dụng thành công.
3. Gửi usage tăng thêm và eventId ổn định. Vị trí/call cần quyền thực tế; không sinh dữ liệu giả.
4. Khi app/dịch vụ đang chạy, lấy policy và commands; có thể khởi đầu với chu kỳ 30 giây, retry có backoff.
5. Lệnh trả dưới dạng `{id,data}`: báo `acknowledged`, thực thi, sau đó `applied` hoặc `failed` kèm errorCode. Chỉ nhận HTTP thành công không có nghĩa đã thực thi trên máy.
6. Tích hợp xin thêm giờ, SOS và xin gỡ theo hợp đồng. Khi nhận 401, dừng đồng bộ và yêu cầu ghép lại.
7. Kiểm tra mã dùng lại, hết hạn, gửi lại eventId, mất mạng rồi đồng bộ, thay phiên bản policy và thu hồi thiết bị.

`GET /api/bootstrap` bổ sung `childPermissions: { [childId]: string[] }`. App quản lý dùng quyền của trẻ đang chọn, không dùng hợp quyền của cả gia đình để bật điều khiển. Role lời mời hỗ trợ `parent`, `teacher`, `babysitter`, giữ tương thích `caregiver`. Giáo viên/bảo mẫu chỉ được cấp `child.read`, `device.read`, `location.read`, `usage.read`, `alerts.read`, `alerts.resolve`. Lời mời phải được nhận bằng đúng email rồi chủ gia đình phê duyệt, chịu giới hạn ngày/ca (Asia/Ho_Chi_Minh), hạn chia sẻ và thu hồi.

Người có `child.write` cập nhật hồ sơ trẻ qua `PUT /api/children/{id}` body `{name,age}` (age 0–17); tạo hồ sơ trẻ vẫn chỉ dành cho chủ gia đình.

Base URL là URL backend Family Care, không phải URL Supabase. Giữ `/api` một lần: ví dụ `https://backend.example/api/device/enroll`. JSON UTF-8, timestamp milliseconds UTC, phút usage có thể là số thập phân, thời lượng cuộc gọi là giây.

Luồng mới xin gỡ app: [hợp đồng chống gỡ và duyệt gỡ](removal-contract.md). Client trẻ cũ chưa thực thi lệnh này; chỉ báo capability khi có OS support thật. App quản lý là web/Android/iPhone PWA.

## Tài khoản và ghép

- Người lớn: `POST /api/auth/register` với `{name,email,password}` (password >=12 ký tự), hoặc `POST /api/auth/login` với `{email,password}`. Giữ cookie session do server trả; không dùng thông tin Supabase Auth thay thế.
- Tạo gia đình: `POST /api/families` với `{name}`; tạo trẻ: `POST /api/children` với `{name,age}`; cần session.
- Tạo mã: `POST /api/pairing` với `{childId}`; nhận `{code,expiresAt}`. Mã dùng một lần trong 10 phút.
- Ghép: `POST /api/device/enroll` với `{code,name,platform:"Android"}`; nhận `{deviceId,token,policy,serverTime}`. Web trẻ dùng platform `Web/iOS`; giá trị `iOS` không chứng minh đã có app trẻ iOS native.
- App trẻ lưu token trong kho bảo mật thiết bị; các endpoint `/api/device/*` sau ghép gửi `Authorization: Bearer <token>`. Không gửi secret Supabase.

## Dữ liệu và chính sách

| Endpoint | Nội dung |
|---|---|
| `POST /api/device/heartbeat` | `{capabilities, battery?, installedApps?, appliedPolicyVersion?, policyError?}` |
| `POST /api/device/events` | `{events:[{eventId,kind,capturedAt,payload}]}`; tối đa 100/batch |
| `GET /api/device/policy` | Policy hiện hành và serverTime |
| `GET /api/device/commands` | Các lệnh chưa hoàn tất, chưa hết hạn; records có `{id,data}` |
| `POST /api/device/commands/{id}/results` | `{status:"acknowledged"|"applied"|"failed",errorCode?}`; ACK trước applied |
| `POST /api/device/unpair` | Thu hồi credential hiện tại |
| `GET /api/bootstrap` | Người quản lý đọc family/records/events; lọc bằng `familyId`, `deviceId`, `date` nếu cần |
| `PUT /api/devices/{id}/policy` | Người quản lý gửi `{expectedVersion,policy}`; xung đột trả 409 |
| `POST /api/devices/{id}/commands` | `{type:"LOCK_SCREEN"|"REFRESH_LOCATION"}`, cần header `Idempotency-Key` UUID |

Capability keys thường dùng: `usage`, `calls`, `location`, `lock`, `app_block`, `uninstall_protection`. Giá trị: `supported`, `permission_required`, `enrollment_required`, `unsupported`, `temporarily_unavailable`. Chỉ báo supported khi OS và trạng thái chia sẻ thực sự cho phép. Heartbeat hỗ trợ `sharingActive` boolean để lưu trạng thái bật/dừng; capability vẫn mô tả quyền và khả năng thực tế. Sau khi thiết bị báo chống gỡ enabled, server giữ yêu cầu phê duyệt gỡ, không cho heartbeat disabled tự bỏ yêu cầu này.

Ví dụ event usage:

```json
{"events":[{"eventId":"unique-device-event-1","kind":"usage","capturedAt":1795000000000,"payload":{"packageId":"com.school.app","minutes":1.5,"nightMinutes":0}}]}
```

Ví dụ chỉ minh họa schema; khi thử phải dùng timestamp hiện tại và dữ liệu kiểm thử được đánh dấu. Usage phải là đoạn tăng thêm, không gửi lại tổng tích lũy bằng eventId mới. `call` payload: `{number,direction:"incoming"|"outgoing"|"missed",duration}`. `location` payload: `{lat,lng,accuracy}`.

Response sự kiện `{accepted:[eventId],inserted}`; chỉ xóa khỏi outbox các ID được xác nhận. Gửi lại cùng eventId không tạo bản ghi trùng. HTTP 401: credential hết hiệu lực; dừng gửi, cần ghép lại. HTTP 409: tải lại trạng thái và kiểm tra xung đột. HTTP 429/5xx/lỗi mạng: giữ dữ liệu, chờ và thử lại có backoff. Không báo đã áp dụng policy chỉ vì HTTP lưu cấu hình trả thành công.

Collector Android 0.2.0 chia usage tại ranh giới giờ/ngày theo timezone của policy, đặt capturedAt trong đoạn tương ứng để không chuyển phút sang ngày/giờ tiếp theo. Nguồn UsageEvents/đồng hồ/đa cửa sổ vẫn cần nghiệm thu từng OS.

Response ACK/result có `{status,serverTime}`. Client phải kiểm tra `status==='acknowledged'` và thời hạn theo server trước khi thực thi; HTTP 200 có thể trả `status:'expired'`. Lưu terminal result trước khi POST, gửi lại theo command ID thay vì thực thi lại lệnh. Retry time-request dùng cùng clientRequestId được kiểm tra trước giới hạn ba yêu cầu đang chờ.
