# Hai APK native — bàn giao ngày 06/12/2026

## Cập nhật phản hồi cấp quyền và vị trí

Các quyền được đọc trực tiếp từ Android: thông báo, Usage Access, vị trí chính xác/gần đúng, GPS hệ thống, nhật ký gọi và Device Admin. Mục đã hoàn tất hiện dấu kiểm, nút xám `Đã cấp…` và bị vô hiệu hóa. Màn hình kiểm tra lại khi trở về Settings và khi quyền đổi trong chế độ nhiều cửa sổ; giữ vị trí cuộn khi render lại. Nếu đã từ chối vĩnh viễn, nút còn thiếu hướng tới Settings thay vì gọi lại hộp thoại không xuất hiện.

Vị trí lấy bằng `LocationManager.getCurrentLocation` trên Android 11+, fallback một lần trên Android cũ. Sau thay đổi quyền/nguồn, service yêu cầu fix mới và gửi lên backend, có trạng thái đang lấy/đã gửi/lỗi rõ ràng. Timeout 20 giây và hủy request/listener khi kết thúc. UI hiển thị tọa độ, sai số, thời điểm, nguồn GPS/mạng và đánh dấu dữ liệu cũ. Không tự tạo tọa độ khi chưa có fix từ Android.

Cờ `mock` và `provider` được gửi trong payload, lưu cùng dữ liệu backend để app quản lý cũng đánh dấu vị trí emulator/mô phỏng. Đã kiểm tra roundtrip bằng GPS mô phỏng trên AVD riêng; chưa kiểm thử vị trí vật lý trên điện thoại thật. Emulator không cung cấp vị trí GPS vật lý của máy tính.

Kiểm chứng: test native cũ thất bại vì nút đã cấp không bị disable; bản sửa pass 17 assertions (gồm trạng thái nút và nguồn vị trí). Native live 10 assertions + điều hướng + kiểm tra `mock/provider` sau khi lưu backend pass; fault suite 20 assertions pass; Node 80/80 và core Java 16+31 pass; build/lint app trẻ và quản lý không lỗi. Review độc lập không phát hiện vấn đề quan trọng trong thay đổi này. Ảnh nút đã cấp trên emulator đang dùng: `outputs/permission-ui-final.png`. Hai APK trong `public/downloads/` đã cập nhật và cài giữ dữ liệu.

## Cập nhật: phụ huynh quyết định, trẻ chỉ gửi yêu cầu

Theo yêu cầu bổ sung ngày 06/12: app trẻ không có quyền tự dừng chia sẻ, tự gỡ ghép hoặc bật/tắt bảo vệ quản lý. Trẻ vẫn xem quy tắc, gửi SOS/vị trí, xin thêm giờ và xin phép gỡ. Các quyền Android vẫn được xin minh bạch; cài APK thông thường không thể cấm người dùng thay đổi cài đặt hệ thống như máy đã enroll Device Owner.

Phụ huynh có quyền `policy.write` đặt `sharingEnabled` tại chi tiết thiết bị; thay đổi đi qua CAS/version/audit hiện có. Backend chặn thu nhận telemetry trong thời gian phụ huynh tạm dừng, lọc inventory/battery và trạng thái chia sẻ từ heartbeat cũ; API `device/unpair` không cho credential trẻ tự thu hồi. Khóa/chống gỡ vẫn phụ thuộc quyền OS; lệnh bật bảo vệ chống gỡ nay do app quản lý gửi.

Kênh nhận policy/lệnh tách khỏi upload dữ liệu. Tạm dừng upload không dừng quản lý: usage vẫn tính cục bộ cho quota khi đã được cấp Usage Access, không đưa dữ liệu thời gian tạm dừng vào hàng đợi gửi. Khi mở lại upload không xóa ledger/cursor quota hoặc quét ngược cuộc gọi trong thời gian tạm dừng.

Lỗi cấp quyền đã được tái hiện trên APK cũ bằng test native (từ chối quyền vị trí làm dịch vụ dừng). Bản sửa cập nhật foreground-service type và đăng ký lại nguồn vị trí ngay trong service hiện tại, cả khi trở về từ Android Settings. Không còn hướng dẫn phải bật chia sẻ lại. Notification quản lý vẫn hiển thị, không có nút tự dừng của trẻ. Android/OS vẫn có thể dừng app; mở app sẽ kết nối lại quản lý, không cam kết chạy vĩnh viễn.

Các mô tả quyền tự dừng chia sẻ trong tài liệu/ảnh kiểm thử lịch sử được thay thế bởi mục cập nhật này.

Kiểm chứng bản cập nhật: `npm test` 80/80 pass; native permission/parent-authority 13 assertions pass trên AVD kiểm thử riêng; native fault 20 assertions pass; native live 10 assertions và điều hướng bốn màn hình pass; core Java 16 + 31 assertions pass; build/lint hai module không có lỗi. Review độc lập đã kiểm tra lại việc chặn tự gỡ ghép, chặn telemetry khi parent pause và duy trì quota cục bộ. APK mới đã thay thế trong `public/downloads/` và cài bằng cập nhật giữ dữ liệu trên emulator chính.

## Thành phẩm

- Quản lý: `public/downloads/family-care-parent-debug.apk`, package `vn.familycare.parent`, `2.0.0-dev`, versionCode 4.
- Trẻ: `public/downloads/family-care-child-debug.apk`, package `vn.familycare.child`, `0.3.0-dev`, versionCode 4.
- Giao diện nằm trong APK. Quản lý đã thay WebView bằng màn hình native; không có ô nhập website trong luồng mở app. Backend vẫn cần thiết cho đăng nhập, ghép và đồng bộ.
- UI dùng chung hệ màu navy/mint/teal, biểu tượng vector, thẻ nội dung, vòng thời gian và bốn mục điều hướng. Không tải ảnh hoặc giao diện từ website.

## Chạy để test trên emulator

Tại `family-care`, chạy `npm run dev:android`. Backend thật dùng SQLite riêng tại `.sites-runtime/android-local/family-care.sqlite`; khóa mã hóa lưu cùng thư mục bị Git bỏ qua. Các migration từ `drizzle/` được áp dụng có ghi nhận. Không tạo tài khoản/hồ sơ/sự kiện mẫu. Dữ liệu tồn tại sau khi khởi động lại backend.

Hai APK debug mặc định gọi `http://10.0.2.2:5173`, địa chỉ Android Emulator truy cập máy phát triển. Cài APK, mở quản lý để đăng ký/đăng nhập, tạo gia đình và hồ sơ trẻ, tạo mã ghép; mở app Con nhập mã, cấp từng quyền cần dùng rồi chủ động bật chia sẻ.

Máy thật cần build với `-PfamilyCareDebugBackendUrl=http://<IP-LAN>:5173` hoặc HTTPS phù hợp. Release yêu cầu `-PfamilyCareBackendUrl=https://<backend>`; task `validateReleaseBackend` chặn build nếu thiếu địa chỉ hoặc không hợp lệ. Không đặt khóa Supabase/server trong APK. Chưa ký bản phát hành hoặc triển khai backend online.

Không sửa `.dev.vars`, `.env.local` hoặc chuyển dữ liệu Supabase sang SQLite. Lượt kiểm thử ban đầu trên cấu hình Supabase hiện có trả HTTP 500 ở yêu cầu xin giờ và có độ trễ lớn; chưa xác minh hoàn chỉnh luồng mới trên database online đó. Dữ liệu kiểm thử riêng tạo trong lượt ấy đã được xóa. Bản bàn giao emulator sử dụng backend local, không khẳng định cloud đã hoạt động đầy đủ.

## Chức năng

Quản lý: đăng ký/đăng nhập, tạo gia đình, thêm/sửa hồ sơ, chọn gia đình/trẻ, ghép và thu hồi thiết bị; tổng quan usage, vị trí gần nhất có thời gian/sai số; đặt quota/app/lịch, gửi lệnh theo capability; duyệt xin thêm giờ và xin gỡ; xử lý cảnh báo; mời người chăm sóc với quyền cụ thể/lịch/ngày/hạn dùng, phê duyệt/thu hồi, nhật ký chủ gia đình và đăng xuất.

Trẻ: ghép một mã dùng một lần; hướng dẫn quyền; vòng thời gian cập nhật theo usage; policy, lịch, hạn mức, ứng dụng đã dùng; xin 5/15/30 phút và lịch sử; SOS, quay số ba mẹ; bật/dừng chia sẻ và đồng bộ; vị trí có nhãn mô phỏng; quy trình xin gỡ/giải phóng quản lý hiện có.

Giữ nguyên cơ chế outbox, chống trùng, credential riêng của thiết bị, foreground service minh bạch và yêu cầu OS enrollment. Cài APK thông thường không tự có quyền chặn app/chống gỡ. Chỉ trạng thái Android xác nhận mới được báo đã thực thi.

## Phân quyền và phiên

- Backend kiểm tra family/child/resource/action ở mỗi request. Quyền từng trẻ không được gộp để dùng cho trẻ khác.
- Chủ gia đình quản trị thành viên và nhật ký; phụ huynh được mời vẫn phải có từng quyền; giáo viên/bảo mẫu giới hạn quyền chăm sóc cơ bản.
- Lời mời đúng email, có lịch/hạn dùng, nhận rồi cần chủ gia đình duyệt; thu hồi/hết lịch hết quyền trên server ngay request tiếp theo.
- UI lấy quyền từng trẻ từ bootstrap. Khi lỗi xác thực/phân quyền hoặc lỗi kiểm tra lại, bỏ snapshot cũ; đang mở app thì kiểm tra lại mỗi 15 giây.
- Cookie quản lý mã hóa AES-GCM/Android Keystore, độc lập WebView/trình duyệt. Network không tự ghi/xóa phiên: chỉ callback đúng Activity/thế hệ request mới nhận phiên. Request giữ cookie tại lúc khởi tạo, tránh đổi tài khoản khi request còn chạy.
- Đăng xuất cố thu hồi server rồi xóa local; mất mạng sẽ nêu chưa xác nhận thu hồi server. Phiên local hết hạn xóa dữ liệu hiển thị. App quản lý chỉ khai báo Internet.

## Kiểm chứng đã chạy

| Kiểm chứng | Kết quả |
| --- | --- |
| `npm test` | 79/79 pass, gồm truy cập chéo trẻ, gia đình, lịch, thu hồi và credential thiết bị không thành phiên quản lý |
| `android/test-core.ps1` | Safety core 16 + child rules 31 assertions pass |
| `ManagerAccessTest` qua javac/java | 9 assertions pass, gồm scope từng trẻ và Origin không có dấu `/` thừa |
| Gradle assembleDebug hai APK + hai AndroidTest APK | Thành công |
| Gradle lintDebug hai module | 0 lỗi; còn cảnh báo compatibility, string resources, custom Canvas và các cảnh báo cũ |
| Native manager với backend thật/SQLite | Đăng nhập, bootstrap, điều hướng native, duyệt xin giờ, backend xác nhận approved; không WebView |
| Native manager vai trò chỉ đọc | Không thấy policy, không có quyền sửa/ghép; gọi PUT trực tiếp bị 403 |
| Native session regression | Response auth chưa được nhận không lưu phiên; 401 cũ không xóa phiên hiện tại; hết phiên xóa snapshot; chờ hơn 15 giây không mất input đăng nhập |
| Native child live | 10 assertions: ghép, policy, usage từ OS Settings, GPS mô phỏng, SOS, xin giờ/gỡ, foreground service và dừng chia sẻ |
| Điều hướng trẻ | Bốn màn hình mở được; ảnh chụp thực tế đã lưu; tài khoản/gia đình/phiên kiểm thử được dọn |
| Release không cấu hình backend | Bị từ chối đúng bởi `validateReleaseBackend` |

Ảnh tại `outputs/native-manager-login.png`, `native-manager-overview.png`, `native-manager-device.png`, `native-manager-requests.png`, `native-manager-family.png`, `child-home.png`, `child-rules.png`, `child-help.png`, `child-settings.png`. Đây là ảnh của hồ sơ kiểm thử có nhãn, không phải dữ liệu người dùng hoặc lời khẳng định theo dõi máy thật.

Chạy kiểm thử native quản lý bằng `node scripts/test-native-manager.mjs`; backend test dùng `node scripts/android-backend.mjs --test` tại cổng 5173 (database tạm trong RAM). Chỉ dùng emulator riêng, đã cài hai app và test APK tương ứng. Không phân phối AndroidTest APK.

## Giới hạn

Bản debug phục vụ test trên emulator cùng máy. Chưa có backend HTTPS online dành cho phát hành, FCM khi app đóng, bản ký production hay kiểm thử trên điện thoại vật lý. Thông báo quản lý là polling khi app mở. AI, nhập/xuất dữ liệu và iOS/web giữ phạm vi cũ, chưa được đưa vào giao diện native đợt này. Font scale lớn/landscape chưa được kiểm chứng đầy đủ trên nhiều model Android.
