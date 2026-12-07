# Bàn giao app quản lý Family Care — 23/11/2026

## Mở app

- Chạy `npm run dev`, mở `http://localhost:5173/` trên máy phát triển.
- Hướng dẫn các chức năng: `/guide`.
- Hướng dẫn cài web/Android/iPhone: `/install`.
- Hợp đồng cho người phát triển app trẻ em: `/integration`.
- Tài liệu có thể tải và gửi riêng: `/integration/family-care-device-api.md` và `/integration/removal-contract.md`.
- APK quản lý thử nghiệm: `public/downloads/family-care-parent-debug.apk`.

Web, APK Android và web app iPhone cùng sử dụng dashboard và backend. Android hỏi URL máy chủ khi mở; Safari dùng URL HTTPS và thêm app vào màn hình chính theo `/install`. Supabase là database phía server, không phải URL app. Khi dùng nhiều thiết bị, chúng phải truy cập cùng backend. LAN phục vụ thử nghiệm; web app iPhone cần được nghiệm thu trên HTTPS và thiết bị thật.

## Phần quản lý đã nối

- Đăng ký/đăng nhập/đăng xuất, gia đình, nhiều trẻ, sửa hồ sơ trẻ theo quyền.
- Mã ghép 12 ký tự dễ nhập, 10 phút, một lần, nút sao chép, đếm ngược, địa chỉ server và xác nhận đúng thiết bị dùng mã đó.
- Danh sách thiết bị, quyền/capability do thiết bị báo, phiên bản quy tắc mong muốn/đã áp dụng, lịch sử lệnh, khóa theo thiết bị khi có capability, thu hồi kết nối.
- Usage theo ngày/giờ/ứng dụng, hạn mức ngày/từng app, danh sách thiết yếu/chặn, lịch tập trung theo ngày trong tuần và hạn chế tạm thời.
- Duyệt yêu cầu thêm giờ, xem cuộc gọi nếu được cấp quyền, vị trí có thời điểm/sai số, vùng an toàn, cảnh báo/SOS và đánh dấu xử lý.
- Lời mời ba/mẹ cộng tác, bảo mẫu và giáo viên: email, quyền theo từng trẻ, ca/ngày/hạn chia sẻ, nhận lời mời, chủ gia đình phê duyệt, thu hồi.
- Báo cáo theo dữ liệu đã nhận, nhập TXT/JSON có xác nhận và phân loại cục bộ; xuất/xóa dữ liệu, nhật ký hoạt động của chủ gia đình.
- Duyệt xin gỡ app theo hợp đồng: quyết định của người quản lý và xác nhận thực thi từ thiết bị là hai trạng thái riêng.

## Tương thích với app trẻ do người khác phát triển

1. Người quản lý tạo trẻ, vào Thiết bị của con và sinh mã.
2. App trẻ gọi `POST {serverUrl}/api/device/enroll` body `{code,name,platform:"Android"}`.
3. Lưu `deviceId`, `token`, `policy`; mọi request sau gửi Bearer token thiết bị.
4. Tích hợp heartbeat, events, policy, commands/results, time-requests, SOS và removal theo tài liệu API.
5. Thử ghép lại mã đã dùng, mã hết hạn, gửi lại eventId, mất mạng, đổi policy và thu hồi token.

Không thay đổi mã nguồn `android/app` hoặc `app/child` trong đợt này. Mã ghép hex cũ vẫn được chấp nhận nếu còn hiệu lực. Invitation `caregiver` cũ vẫn hoạt động. Không cần migration database mới.

## Giới hạn bàn giao

- APK là bản debug để kiểm thử, chưa phải bản ký phát hành/Google Play.
- Chưa nghiệm thu trên Android/iPhone vật lý trong đợt này.
- Chưa triển khai thay đổi lên hosting dùng chung trong đợt này; chạy local không tự cập nhật website online.
- App quản lý cần mạng. Thông báo dùng polling khi mở, chưa có push nền khi đóng app.
- Quyền OS, thu thập dữ liệu và thực thi khóa/chặn thuộc app trẻ em; dashboard không tự tạo những khả năng đó.
- Báo cáo hiện dùng thống kê/quy tắc và bộ phân loại cục bộ; không tự đọc inbox hoặc có LLM đã huấn luyện sẵn.
- Lời mời chia sẻ link thủ công, chưa gửi email tự động hoặc có khôi phục mật khẩu qua email.

## Xác minh

Kết quả và lệnh nghiệm thu cuối cùng được ghi trong kế hoạch `docs/superpowers/plans/2026-11-23-manager-completion.md`.

Review độc lập phát hiện và đã sửa: quyền ghép không có quyền xem policy vẫn xác nhận được đúng thiết bị; mã có dấu phân nhóm hiển thị dán lại vẫn được chấp nhận. Các thay đổi này có test hồi quy API. Không hoãn hai phát hiện đó.
