import Link from 'next/link';

const endpoints=[
 ['POST','/api/device/enroll','Ghép bằng mã; không cần tài khoản trẻ'],
 ['POST','/api/device/heartbeat','Gửi pin, khả năng và phiên bản quy tắc đã áp dụng'],
 ['POST','/api/device/events','Gửi thời gian sử dụng, cuộc gọi, vị trí'],
 ['GET','/api/device/policy','Nhận quy tắc hiện tại'],
 ['GET','/api/device/commands','Nhận lệnh đang chờ'],
 ['POST','/api/device/commands/{id}/results','Báo đã nhận / đã áp dụng / thất bại'],
 ['POST','/api/device/time-requests','Xin thêm 5, 15 hoặc 30 phút'],
 ['GET','/api/device/time-requests','Theo dõi kết quả duyệt thêm giờ'],
 ['POST','/api/device/sos','Gửi SOS cho người quản lý'],
 ['POST','/api/device/removal-requests','Xin phép gỡ ứng dụng'],
 ['GET','/api/device/removal-requests','Theo dõi quyết định cho phép gỡ'],
 ['POST','/api/device/unpair','Hủy liên kết và thu hồi token'],
];
export default function IntegrationGuide(){return <main className="guide-page">
 <Link className="brand" href="/">Family Care</Link><h1>Kết nối app trẻ em của nhóm bạn</h1>
 <p>App quản lý sinh mã; app trẻ em nhập mã và gọi API của cùng máy chủ. Bạn có thể dùng Android native, Flutter hoặc React Native để viết app trẻ em.</p>
 <div className="toolbar"><a className="button primary" href="/integration/family-care-device-api.md" download>Tải tài liệu API để gửi cho bạn</a><Link className="button light" href="/guide">Hướng dẫn app quản lý</Link></div>
 <section className="card"><h2>1. Tạo mã trên app quản lý</h2><ol><li>Đăng ký/đăng nhập, tạo gia đình và thêm hồ sơ trẻ.</li><li>Chọn đúng trẻ, mở “Thiết bị của con”, chọn “Tạo mã ghép”.</li><li>Gửi địa chỉ máy chủ và mã 12 ký tự cho app trẻ em. Mã dùng một lần, có hiệu lực 10 phút.</li></ol><p className="info-box">Địa chỉ máy chủ là URL Family Care, không phải URL Supabase. Điện thoại cần truy cập được URL này. Localhost trên điện thoại không trỏ về máy tính của bạn.</p></section>
 <section className="card"><h2>2. Ghép từ app trẻ em</h2><p>Gọi endpoint sau trên máy chủ Family Care. Không cần cookie đăng nhập của phụ huynh.</p><pre>{`POST /api/device/enroll
Content-Type: application/json

{
  "code": "MÃ_ĐƯỢC_CẤP",
  "name": "Điện thoại của con",
  "platform": "Android"
}`}</pre><p>HTTP 201 trả về <code>deviceId</code>, <code>token</code>, <code>policy</code> và <code>serverTime</code>. Lưu token trong kho bảo mật của hệ điều hành; các request tiếp theo gửi:</p><pre>{`Authorization: Bearer <token>
Content-Type: application/json`}</pre><p>Mã cho phép nhập chữ thường, dấu gạch hoặc khoảng trắng. Không lưu mã ghép làm mật khẩu. Token riêng cho từng thiết bị; không nhúng khóa server hoặc khóa Supabase vào app.</p></section>
 <section className="card"><h2>3. Đồng bộ dữ liệu và nhận quy tắc</h2><p>App trẻ em chủ động gửi dữ liệu đã được cấp quyền và lấy quy tắc/lệnh khi đang hoạt động. Có thể bắt đầu kiểm thử với chu kỳ 30 giây, tăng thời gian chờ khi lỗi mạng.</p><div className="table-wrap"><table><thead><tr><th>Phương thức</th><th>Endpoint</th><th>Mục đích</th></tr></thead><tbody>{endpoints.map(([method,path,label])=><tr key={path+method}><td>{method}</td><td><code>{path}</code></td><td>{label}</td></tr>)}</tbody></table></div>
 <h3 className="subheading">Heartbeat</h3><pre>{JSON.stringify({capabilities:{usage:'supported',location:'permission_required',calls:'unsupported',lock:'unsupported',app_block:'unsupported'},battery:85,appliedPolicyVersion:1},null,2)}</pre>
 <h3 className="subheading">Sự kiện sử dụng</h3><pre>{JSON.stringify({events:[{eventId:'uuid-duy-nhat-cua-su-kien',kind:'usage',capturedAt:'Date.now() — số mili giây, không phải chuỗi',payload:{packageId:'com.example.learning',minutes:1.5,nightMinutes:0}}]},null,2)}</pre><p>Gửi tối đa 100 sự kiện/lần. <code>minutes</code> là phút tăng thêm, không phải tổng ngày. Giữ nguyên <code>eventId</code> khi gửi lại để tránh đếm trùng. Dữ liệu ví dụ chỉ mô tả cấu trúc.</p></section>
 <section className="card"><h2>4. Xác nhận lệnh và xử lý lỗi</h2><p>Lấy danh sách lệnh dạng records <code>{'{id, data}'}</code>. Báo <code>acknowledged</code> khi nhận, rồi <code>applied</code> sau khi thực thi thành công hoặc <code>failed</code> kèm <code>errorCode</code>. Lệnh gồm <code>SYNC_POLICY</code>, <code>LOCK_SCREEN</code>, <code>REFRESH_LOCATION</code> và <code>ALLOW_REMOVAL</code>.</p><ul><li><strong>400:</strong> kiểm tra cấu trúc dữ liệu.</li><li><strong>401:</strong> token bị thu hồi; dừng đồng bộ và ghép lại.</li><li><strong>409:</strong> mã hết hạn/đã dùng hoặc trạng thái đã đổi; đọc lại trạng thái.</li><li><strong>429:</strong> đợi ít nhất một phút trước khi thử ghép tiếp.</li><li><strong>Lỗi mạng/5xx:</strong> giữ hàng đợi và thử lại có giãn cách.</li></ul><p className="info-box">Chỉ báo capability “supported” khi app trẻ em có quyền và thực thi được trên máy thật. App quản lý hiển thị kết quả gửi về; việc chặn ứng dụng, thu thập dữ liệu và thực thi lệnh thuộc app trẻ em.</p></section>
 <section className="card"><h2>5. Kiểm thử liên kết giữa hai app</h2><ol><li>Ghép bằng mã mới; kiểm tra đúng hồ sơ và tên thiết bị trên dashboard.</li><li>Gửi heartbeat và một sự kiện kiểm thử; kiểm tra pin, khả năng và thống kê.</li><li>Đổi hạn mức từ quản lý; đọc policy mới và xác nhận phiên bản đã áp dụng.</li><li>Gửi yêu cầu thêm 15 phút và SOS từ app trẻ em; duyệt và xử lý từ quản lý.</li><li>Thử lại cùng eventId, mã ghép đã dùng, mất mạng và thu hồi kết nối.</li></ol></section>
 <Link className="button light" href="/">Về app quản lý</Link>
 </main>;}
