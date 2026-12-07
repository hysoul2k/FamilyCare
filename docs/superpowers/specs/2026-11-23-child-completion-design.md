# App Android dành cho trẻ

Yêu cầu: hoàn thiện app trẻ trong dự án, nối backend thật của app quản lý. Người dùng đã giao quyền chủ động (`yolo`); lựa chọn dưới đây do người triển khai quyết định.

## Cách triển khai

Mở rộng Kotlin native hiện có thay vì viết lại Flutter/React Native hoặc bọc web: giữ Keystore, collector, foreground service và hợp đồng API đã có. Không phát sinh dependency runtime. Giữ các thay đổi chưa commit của app quản lý; triển khai tại checkout hiện tại để dùng đúng API đang chạy.

## Trải nghiệm

Trước ghép: địa chỉ backend, tên thiết bị, mã dùng một lần và giải thích chia sẻ. Sau ghép: bốn mục Trang chủ (trạng thái, usage, vị trí, đồng bộ), Quy tắc (quota, lịch, app, xin giờ và lịch sử), Trợ giúp (SOS, quay số phụ huynh), Cài đặt (quyền, chia sẻ, chống gỡ, xin gỡ, gỡ ghép). Hiển thị tiếng Việt có dấu, không JSON thô; lỗi có giải thích; thao tác mạng ngoài UI thread, ngăn bấm lặp.

## Chức năng và ràng buộc

- Tài khoản của thiết bị là token ghép riêng; không đăng nhập bằng tài khoản phụ huynh. HTTPS; debug chỉ cho HTTP loopback/LAN, URL gốc, không Supabase project URL.
- Chỉ thu telemetry khi bật chia sẻ; notification có nút dừng. Không tự bật sau reboot. Khi trở về app, cập nhật trạng thái quyền/service; cấp quyền mới cần khởi động lại dịch vụ bằng thao tác chủ động.
- GPS thật qua Android LocationManager: hỗ trợ fine/coarse, timestamp và accuracy; timeout báo lỗi, không giả tọa độ. Lưu bản vị trí gần nhất và hàng đợi offline; gửi tăng thêm, dedup.
- Usage/call theo quyền, chia đoạn usage theo giờ/ngày để báo cáo đúng ranh giới; không đọc tin nhắn mạng xã hội, không ghi âm.
- Xem policy và trạng thái thực thi thật. Máy cài thường không chặn app. Device/profile owner mới áp dụng quota/lịch/chặn app; Device Admin mới khóa màn hình.
- Xin thêm 5/15/30 phút, lý do 1–500 ký tự, UUID giữ nguyên khi retry cùng yêu cầu. SOS cần backend xác nhận; không mô tả như dịch vụ khẩn cấp. Quay số bằng ACTION_DIAL.
- Xin gỡ có lịch sử. Chống gỡ chỉ khi OS có quyền device/profile owner, bật chủ động; ALLOW_REMOVAL phải ACK, bỏ suspension/chống gỡ và quyền owner của chính app khi OS cho phép, kiểm tra OS, báo applied rồi xóa token. Giữ kết quả pending khi mạng lỗi, không thực thi lại sau hết hạn. Không tự reset/enroll hoặc thay owner ngoài phê duyệt gỡ rõ ràng của chủ gia đình.
- Dừng chia sẻ và gỡ ghép là hai thao tác riêng. Khi chống gỡ đang bật, gỡ ghép không được vượt luồng duyệt. 401 dừng chia sẻ, giữ trạng thái phục hồi OS nếu dọn không được.

## Xác minh

Pure Java tests cho URL/validation/retry/timestamp/usage boundaries; API integration tests cho consent/time idempotency; Gradle compile/lint, APK copy và checksum; emulator smoke nếu môi trường cho phép. Không gọi emulator GPS là GPS vật lý. Máy thật, OEM và managed enrollment ghi rõ chưa nghiệm thu nếu chưa thực hiện.
