# Thiết kế hai APK Android Family Care

Trạng thái: người dùng đã duyệt triển khai (“làm luôn, giao diện cực đỉnh cho t”). Yêu cầu ngày 06/12/2026 thay thế ưu tiên web/PWA trong tài liệu cũ: tập trung app quản lý và app trẻ em, giao diện chuyên nghiệp, phân quyền chặt chẽ.

Cập nhật đã được người dùng chốt sau khi thử: mọi chính sách do phụ huynh quyết định; trẻ chỉ xem và gửi yêu cầu. Bỏ quyền tự dừng chia sẻ/tự gỡ ghép trong app trẻ; chuyển `sharingEnabled` và bật chống gỡ sang quyền quản lý phụ huynh. Quyền hệ điều hành vẫn phải được cấp qua Android. Chi tiết và kiểm chứng mới nhất ở `docs/native-apk-delivery.md`, mục cập nhật này thay thế các mô tả chia sẻ do trẻ chủ động bên dưới.

## Mục tiêu và lựa chọn kiến trúc

Hai ứng dụng Android có giao diện, điều hướng và tài nguyên nằm trong APK. Mở app trực tiếp, không có bước nhập địa chỉ website trong luồng sử dụng thông thường. Backend tiếp tục phục vụ tài khoản, đồng bộ, phân quyền và dữ liệu chung; đóng gói APK không có nghĩa là bỏ kết nối mạng.

Các phương án đã cân nhắc:

1. Giữ WebView hoặc đóng gói giao diện web: tái sử dụng nhanh, nhưng không phù hợp mong muốn làm lại app Android.
2. Kotlin native cho cả hai APK: tái sử dụng app trẻ, dịch vụ Android và hợp đồng backend hiện có; thay WebView quản lý bằng màn hình native. Đây là phương án đề xuất của người triển khai.
3. Viết lại bằng Flutter/React Native: thêm hệ công cụ và phải nối lại dịch vụ quản lý thiết bị đã có; không chọn cho đợt này.

Giữ namespace `vn.familycare.parent` và `vn.familycare.child`, minSdk 26, compile/targetSdk theo cấu hình dự án đang có. Tách giao diện, trạng thái, API và kho phiên thành các lớp riêng; không tiếp tục dồn toàn bộ chức năng vào MainActivity. Chọn thư viện giao diện Android phù hợp công cụ build đã kiểm chứng khi lập kế hoạch triển khai.

## Phạm vi bàn giao

- APK quản lý native: đăng ký/đăng nhập, thiết lập gia đình, hồ sơ trẻ, ghép thiết bị, tổng quan, quy tắc, trạng thái thực thi, vị trí gần nhất, cảnh báo, duyệt xin giờ, duyệt xin gỡ, quản lý người chăm sóc và nhật ký quản trị.
- APK trẻ: ghép mã, hướng dẫn quyền, thời gian sử dụng, quy tắc, xin thêm giờ, SOS/liên hệ gia đình, trạng thái đồng bộ, bật/dừng chia sẻ và luồng xin gỡ hiện có.
- Chỉ hiển thị dữ liệu thật. Có trạng thái chưa thiết lập, chưa có dữ liệu, đang tải, thiếu quyền, mất mạng, hết phiên và lỗi có nút thử lại.
- Chức năng AI, nhập/xuất dữ liệu và iOS/web không là trọng tâm của đợt APK này. Giữ API hiện có và không đưa nút chưa hoạt động vào APK.
- Bàn giao hai APK debug mới, cài lên emulator và ảnh màn hình thực tế. Release ký phát hành và triển khai backend online là công việc riêng cần đích triển khai/khóa ký thực tế.

## Thiết kế giao diện

Ngôn ngữ tiếng Việt. Màu xanh đậm và xanh ngọc cho quản lý; xanh lá nhẹ và điểm nhấn ấm cho trẻ. Dùng nền trung tính, khoảng cách nhất quán, biểu tượng cùng phong cách, chữ rõ thứ bậc, nút chạm tối thiểu 48dp. Không dùng emoji thay toàn bộ hệ biểu tượng. Hỗ trợ bàn phím, phóng chữ, thanh hệ thống và màn hình nhỏ.

Quản lý có thanh điều hướng dưới: Tổng quan · Thiết bị · Thông báo · Gia đình. Chọn gia đình/trẻ đang xem ở đầu màn hình và thể hiện vai trò hiện tại. Trang chi tiết thiết bị dẫn tới giới hạn ứng dụng, lịch học/ngủ, vị trí và lịch sử đồng bộ.

```text
FAMILY CARE                    [Tài khoản]
Gia đình Minh · Chủ gia đình
[Chọn trẻ: An                       v]

Xin chào, ba mẹ
[Thiết bị kết nối] [Phút sử dụng hôm nay]
[Xin thêm giờ / Xin gỡ cần duyệt          ]
[Thiết bị của An · đồng bộ cách đây ...   ]
[Giới hạn và lịch] [Vị trí gần nhất       ]

Tổng quan | Thiết bị | Thông báo | Gia đình
```

Trẻ có thanh điều hướng dưới: Hôm nay · Quy tắc · Gia đình · Thiết bị. Luồng ghép gồm giới thiệu ngắn, nhập mã, xác nhận gia đình/thiết bị, hướng dẫn quyền và chủ động bật chia sẻ. Mỗi quyền có mô tả mục đích và trạng thái riêng.

```text
Chào An!
[Vòng thời gian: đã dùng / hạn mức hôm nay]
[Xem quy tắc]           [Xin thêm giờ]
[Kết nối gia đình · đang chia sẻ / đã dừng]
[Liên hệ ba mẹ]                   [SOS]

Hôm nay | Quy tắc | Gia đình | Thiết bị
```

Thời gian/quota chỉ trình bày theo dữ liệu thực có. Phân biệt số liệu quan sát trên máy, số liệu backend và thời điểm cập nhật. Vị trí có thời gian/sai số; không gọi vị trí cũ là trực tiếp. Lệnh phân biệt đang gửi, đã nhận, đã thực thi, thất bại.

## Phiên và kết nối

- Backend URL là cấu hình build dùng chung cho hai APK. Debug emulator có giá trị mặc định nội bộ; release cần HTTPS hợp lệ, thiếu cấu hình phải chặn build hoặc báo cấu hình chưa sẵn sàng, không tự dùng localhost.
- Giữ cơ chế session quản lý hiện tại nếu đáp ứng native: kho cookie/phiên riêng của client, mã hóa bí mật bằng Android Keystore, không chia sẻ phiên với trình duyệt. Đăng xuất thu hồi phía server và xóa kho phiên riêng của tài khoản. Không lưu mật khẩu. Không tự đổi sang bearer cho quản lý nếu chưa có thiết kế thu hồi tương đương.
- Credential trẻ giữ độc lập và chỉ gọi nhóm API thiết bị. Không đưa session phụ huynh vào app trẻ. Không nhúng service-role key, khóa database hoặc khóa mã hóa server trong APK.
- 401 xóa trạng thái phiên phù hợp và đưa về đăng nhập/ghép lại. 403 làm mới quyền và xóa dữ liệu không còn được xem. Khi chuyển gia đình/trẻ phải hủy kết quả request cũ, không để dữ liệu cũ ghi đè màn hình mới.
- Mất mạng: giao diện vẫn mở, hiển thị mất kết nối; không tự báo thành công cho thao tác quản lý chưa được server xác nhận. App trẻ tiếp tục cơ chế policy/outbox hiện có.

## Ma trận quyền nghiệp vụ

Backend là nơi quyết định quyền trên từng request, từng gia đình, từng trẻ và thời điểm hiện tại. Ẩn nút trong app chỉ là trải nghiệm. Mặc định từ chối; không dùng hợp nhất quyền của mọi trẻ để cho phép thao tác trên một trẻ cụ thể.

| Chủ thể | Phạm vi |
| --- | --- |
| Chủ gia đình | Quản trị gia đình của mình, hồ sơ trẻ, thiết bị, policy, duyệt yêu cầu, mời/thu hồi người chăm sóc, nhật ký. |
| Phụ huynh được mời | Chỉ các quyền được cấp trên từng trẻ, trong lịch và thời hạn còn hiệu lực. Không tự mời thêm người hoặc xuất toàn bộ dữ liệu gia đình. |
| Giáo viên/bảo mẫu/người chăm sóc | Giới hạn tập quyền chăm sóc hiện có: xem hồ sơ/thiết bị/vị trí/usage/cảnh báo và xử lý cảnh báo khi được cấp. Không tự nâng quyền, xem cuộc gọi hoặc thay policy. |
| Thiết bị trẻ | Chỉ policy, telemetry và yêu cầu của chính thiết bị; không đọc dữ liệu trẻ khác hoặc gọi API quản lý. |

Lời mời gắn email người nhận, từng trẻ, quyền cụ thể, lịch, hạn dùng; nhận lời mời rồi chủ gia đình phê duyệt trước khi truy cập. Hiển thị quyền và thời hạn trước khi xác nhận. Thu hồi/hết lịch phải hết quyền ở request tiếp theo và xóa dữ liệu không còn được xem trong app khi phát hiện thay đổi.

Nhật ký ghi actor, hành động, đối tượng và thời điểm; không ghi mật khẩu, token hoặc payload riêng tư. Các thao tác nhạy cảm có màn hình xác nhận nêu đúng trẻ/thiết bị và tác động. Rà soát API hiện có thay vì giả định toàn bộ kiểm tra quyền đang đủ.

## Quyền hệ điều hành Android

- Quản lý chỉ cần Internet cho phạm vi này; không xin vị trí, nhật ký gọi hoặc quản trị thiết bị của phụ huynh.
- Trẻ xin Usage Access, thông báo, vị trí và nhật ký gọi theo từng chức năng. Từ chối quyền tùy chọn vẫn cho dùng các chức năng còn lại. Kiểm tra lại sau khi quay về từ Settings.
- Không tự bật Device Admin/Device Owner. Giữ khác biệt cài thường và thiết bị được quản trị. Chặn ứng dụng/chống gỡ chỉ có trạng thái thực thi khi OS cho phép; không giả báo thành công.
- Giữ foreground service có thông báo rõ, kiểm soát chia sẻ và cơ chế phục hồi/quy trình xin gỡ đã có. Không thay đổi hợp đồng gỡ app để làm đẹp giao diện.

## Tiêu chí nghiệm thu

1. Hai APK cài và chạy được trên emulator; giao diện native và không yêu cầu nhập URL trong lần mở bình thường.
2. Luồng thật: đăng ký/đăng nhập → gia đình/trẻ → mã ghép → app trẻ ghép → cấp quyền/bật chia sẻ → quản lý xem dữ liệu → xin giờ/duyệt → đồng bộ policy.
3. Kiểm thử request trực tiếp: chưa đăng nhập; tài khoản gia đình khác; quyền của trẻ A dùng với trẻ B; vai trò chỉ đọc gửi lệnh/sửa policy; lời mời chưa duyệt/hết hạn/thu hồi/ngoài lịch; credential trẻ gọi API quản lý. Tất cả phải bị từ chối và không rò dữ liệu.
4. Kiểm tra hết phiên, đăng xuất/đăng nhập tài khoản khác, chuyển trẻ/gia đình, mất mạng/thử lại, từ chối/thu hồi quyền Android, xoay màn hình và dữ liệu trống.
5. Build cả hai module, Android lint, kiểm thử lõi và bộ kiểm thử backend phù hợp; bổ sung kiểm thử cho thay đổi xác thực/phân quyền. Không dùng test có thao tác xóa dữ liệu trên tài khoản thật.
6. Bàn giao đường dẫn hai APK, ảnh màn hình, các luồng đã chạy và giới hạn còn lại có bằng chứng. Chưa có backend online được cấu hình thì ghi rõ bản test dùng backend local, không gọi là bản phát hành dùng mọi nơi.

## Thứ tự triển khai đề xuất

1. Kiểm chứng build Android và hợp đồng API; rà soát/thêm kiểm thử phân quyền.
2. Nền tảng UI native, cấu hình server và kho phiên.
3. App quản lý theo luồng chính, sau đó người chăm sóc/nhật ký.
4. Làm lại giao diện app trẻ và luồng cấp quyền, giữ các dịch vụ đã có.
5. Kiểm thử tích hợp, rà soát quyền, build/cài emulator, bàn giao APK.

Người dùng giao người triển khai tự quyết chi tiết giao diện và cách thực hiện. Không cần người dùng quyết định chi tiết lớp, tên file hoặc thư viện khi đã duyệt mục tiêu và phạm vi.
