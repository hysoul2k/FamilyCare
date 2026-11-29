# Hoàn thiện quản lý và cập nhật yêu cầu trực tiếp

Yêu cầu: app quản lý hoạt động đầy đủ theo phạm vi hiện có, tự cập nhật yêu cầu từ app trẻ, quản lý YouTube/Zalo theo nền tảng và khả năng máy đang kết nối. User đã giao quyền chủ động/yolo; không cần mở lại lựa chọn kỹ thuật thường lệ. Không ghi đè công việc app trẻ/manager hiện có hoặc chuyển database.

## Cách triển khai

Giữ dashboard React/Vinext và API chung. Chọn SSE cho thông báo thay đổi, revision lưu service_state để nhiều worker/SQLite/Supabase thấy cùng trạng thái; client tải snapshot đã phân quyền sau thay đổi. Fallback polling revision khi SSE không dùng được, tự nối lại khi online/focus. So với chỉ tăng polling toàn bộ bootstrap, cách này giảm tải và cho trạng thái kết nối rõ ràng; Supabase Realtime client trực tiếp không phù hợp vì dữ liệu hiện được truy cập qua server secret và phân quyền theo trẻ/ca. Không tạo/publish Site mới; phiên này tiếp tục bản local.

## Hành vi

- SSE check khoảng 2 giây, ngừng khi tab ẩn, kết nối lại khi trở về. Thay đổi khi mở kết nối được bắt lại. Refresh single-flight/coalesced, không đè form hoặc khôi phục dữ liệu sau logout/đổi gia đình. Mất mạng có thông báo tiếng Việt và retry; không coi navigator.online là đã kết nối backend.
- Sau mutation thành công, ghi revision family. Event không chứa dữ liệu riêng tư. Mỗi lần kiểm tra lại session/grants/ca/hạn, ngắt truy cập khi thu hồi. Revision ghi lỗi sau business commit không biến thao tác đã thành công thành thất bại; snapshot fallback định kỳ bắt lại trạng thái.
- Mục Yêu cầu của con: xin giờ, SOS và xin gỡ; hiển thị trẻ/thiết bị/thời gian/trạng thái, badge chờ và duyệt đúng quyền theo từng trẻ. Yêu cầu mới ở trẻ khác cũng được báo. Không phát thông báo cho toàn bộ dữ liệu lịch sử khi mới đăng nhập.
- Quản lý app: tìm theo tên hoặc package, chọn đúng trẻ/thiết bị, hướng dẫn thiếu danh sách, hỗ trợ hạn mức/thiết yếu/chặn/bỏ chặn; ngăn bấm lặp. Hiển thị nền tảng, khả năng thực tế, policy mong muốn/đã áp dụng/lỗi và phân biệt khóa màn hình với chặn từng app.
- Android thực thi bằng device/profile owner; không tự enrollment/reset. iOS/Web không hiển thị trạng thái đã chặn khi chưa có native Family Controls. Hướng dẫn in-product và tài liệu mô tả rõ hai nền tảng. Không xây native iOS trong task quản lý Windows.
- App trẻ web nhận policy/phản hồi tự động trong vài giây khi mở. Android giữ vòng sync có giới hạn và notification/consent hiện có; không có lời hứa realtime khi OS dừng service hoặc app quản lý đã đóng.

## Nghiệm thu

Unit/integration SQLite và PostgreSQL: revision đổi sau xin giờ/SOS/heartbeat/policy/results, isolation, expiry/revoke/logout, failure retry. Client tests: event reconnect/cleanup, single-flight, stale scope và fallback. Browser hai phiên độc lập: yêu cầu tự xuất hiện/duyệt/policy phản hồi không bấm refresh; app block/bỏ chặn theo máy supported vs iOS/Web, permission matrix, mọi luồng manager hiện có. Typecheck/build và APK quản lý nếu UI cần cập nhật wrapper. Hardware lock chưa nghiệm thu thì ghi rõ, không dùng mocked tests làm bằng chứng OS đã khóa YouTube/Zalo vật lý.
