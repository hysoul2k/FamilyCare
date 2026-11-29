# Bàn giao app Android của trẻ — 23/11/2026

Bản `0.2.0-dev`, versionCode 2, package `vn.familycare.child`, Android 8+ (minSdk 26 / targetSdk 35). APK debug đã ký bằng debug key, chưa là bản phát hành qua store.

## Chức năng

| Nhóm | Hành vi |
|---|---|
| Kết nối | Nhập URL gốc, tên máy và mã một lần; token riêng bằng Keystore; không dùng tài khoản ba mẹ |
| Trang chủ | Trạng thái dịch vụ/chia sẻ, lần đồng bộ thành công, usage quan sát, số sự kiện chờ, vị trí mới nhất có thời gian/sai số |
| Quy tắc | Hạn mức và bonus đúng ngày, lịch tập trung, app thiết yếu/app cấm/hạn mức từng app, phiên bản và lỗi thực thi thật |
| Xin giờ | 5/15/30 phút, lý do, ID ổn định khi gửi lại, lịch sử và phản hồi ba mẹ |
| Trợ giúp | SOS có receipt từ server, thông báo chưa xác nhận ba mẹ đã đọc; mở trình quay số để gọi ba mẹ |
| Quyền | Usage Access, fine/coarse location, nhật ký gọi tùy chọn, thông báo, Device Admin để khóa; mở cài đặt/thu hồi |
| Telemetry | UsageEvents tăng thêm chia theo giờ/ngày, GPS thật từ LocationManager, call metadata khi có quyền, hàng đợi có biên và gửi lại |
| Quản lý OS | Chặn/quota/lịch chỉ cho device/profile owner; khóa cần Device Admin; chống gỡ bật chủ động khi owner |
| Xin gỡ | Yêu cầu/lịch sử, owner phê duyệt, ACK xác thực theo giờ server, lưu tiến trình, bỏ suspension và quản lý riêng của app nếu OS cho phép, báo kết quả rồi thu hồi token |
| Tính bền vững | Backoff 30–900 giây, tác vụ giữ qua recreation, hủy yêu cầu bật khi đã dừng, journal chống thực thi lặp lệnh, xóa dữ liệu gia đình khi revoked |

Không tự bật chia sẻ sau reboot, không tự cấp quyền/reset/enroll, không đọc tin nhắn mạng xã hội hoặc ghi âm. Web/iPhone trẻ hiện có vẫn là foreground PWA với phạm vi hạn chế; đây là bản Android native.

## Xác minh

- `npm test`: 61/61 pass, gồm SQLite và adapter PostgreSQL thử nghiệm.
- `npm run typecheck`: pass.
- `android/test-core.ps1`: 16 safety + 29 child rule assertions pass; URL root/LAN, validation, ranh giới giờ/ngày, backoff, quyền hiện tại và ACK/hết hạn.
- Gradle `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`: pass; lint 0 errors / 6 warnings. Warnings gồm target SDK, literal tiếng Việt, API/manifest Android tương thích, không có baseline tắt hàng loạt.
- Native fault instrumentation: 17 assertions pass. ID retry, POST thành công/history lỗi, ACK expired, journal terminal result mất mạng, release hết hạn không khóa sync, call backlog thiếu quyền, wipe khi revoked, tác vụ đang chạy không nhận submit thứ hai.
- Native live integration: 10 assertions pass. Ghép bằng mã thật, policy/heartbeat, time/removal requests, SOS, foreground service, GPS mô phỏng được receipt đúng event ID, usage thực từ tương tác Settings trên emulator, dừng sharing vẫn cập nhật control.
- Backend kiểm tra đã nhận location, usage Settings, SOS, time/removal requests, sharingActive false; test tự xóa gia đình/tài khoản và cho app xác nhận revoked để xóa session local.
- Điều hướng bốn màn hình và ảnh tại `outputs/child-{home,rules,help,settings}.png`; log kiểm thử trong `outputs/child-*.log` (ignored).
- Independent reviewer phát hiện 1 critical + 9 important; đã sửa và kiểm chứng bằng các regression/native tests nêu trên. Không có finding minor được hoãn.

## Giới hạn nghiệm thu

GPS dùng `emu geo fix` là mô phỏng; chỉ usage Settings là sự kiện thực từ OS emulator. Chưa nghiệm thu GPS vật lý/độ chính xác khi di chuyển, cuộc gọi thực, OEM/Doze/khởi động lại, managed quota/chặn app, giải phóng device/profile owner và chống gỡ trên máy thật. Chưa có push thông báo cho ba mẹ khi đóng app; SOS cần ba mẹ mở dashboard. Không coi HTTP gửi lệnh thành công là OS đã thực thi.

Profile owner có thể cần quản trị viên giải phóng profile. Nếu OS từ chối hoặc phê duyệt hết hạn trong lúc mất mạng, app giữ thông tin phục hồi và báo rõ, không tự coi đã gỡ thành công. Việc bỏ quyền owner của chính app chỉ xảy ra trong lệnh gỡ do chủ gia đình phê duyệt. API Android đối chiếu: [DevicePolicyManager](https://developer.android.com/reference/android/app/admin/DevicePolicyManager), [LocationManager](https://developer.android.com/reference/android/location/LocationManager), [Foreground service types](https://developer.android.com/about/versions/14/changes/fgs-types-required).

## Cài dùng thử

1. Mở `/install`, tải **APK trẻ Android**; ba mẹ dùng web hoặc APK quản lý.
2. Nhập cùng backend. Emulator Android Studio trên máy server: `http://10.0.2.2:5173`; điện thoại cùng Wi-Fi: URL LAN server in ra; production dùng HTTPS.
3. Ba mẹ tạo hồ sơ/mã ghép; con nhập mã, cấp từng quyền rồi bật chia sẻ.
4. Xem Quy tắc/Trợ giúp/Cài đặt để thử các luồng. Dừng chia sẻ có hiệu lực riêng với quy tắc quản lý OS đã áp dụng.

## Artifact

`public/downloads/family-care-child-debug.apk`: **982746 bytes**.

SHA256: `0614E654E2082C78ADCC2927E3F9290BFF84E180E3F0CD40455C6C866FB25DEF`.

APK tải về là cùng binary với `android/app/build/outputs/apk/debug/app-debug.apk`. Không đưa AndroidTest APK vào thư mục tải về. Các thay đổi của task được để trong checkout hiện tại, không commit/merge hoặc đẩy kèm thay đổi app quản lý đã có trước task.
