package vn.familycare.parent

import android.app.AlertDialog
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.text.InputType
import org.json.JSONObject
import vn.familycare.ui.CareUi
import vn.familycare.ui.CareIcon
import vn.familycare.ui.CareRing

internal fun MainActivity.managerHeader(root:LinearLayout){
 val r=ui.row().apply{setPadding(ui.dp(22),ui.dp(12),ui.dp(22),ui.dp(8))}
 val col=ui.column();ui.eyebrow(col,"FAMILYCARE");ui.text(col,snapshot?.optJSONObject("family")?.optString("name")?:"Không gian gia đình",15f,CareUi.INK,true)
 col.setOnClickListener{val f=snapshot?.optJSONArray("families").objects();if(!busy&&!f.isNullOrEmpty())AlertDialog.Builder(this).setTitle("Chọn gia đình").setItems(f.map{it.optString("name")}.toTypedArray()){_,i->switchFamily(f[i].optString("id"))}.show()}
 r.addView(col,LinearLayout.LayoutParams(0,-2,1f));ui.iconButton(r,"refresh","Làm mới dữ liệu"){if(!busy){notice="";refresh()}}
 ui.iconButton(r,"family","Tài khoản và gia đình"){if(!busy){tab=3;detail="";render()}};root.addView(r)
}

internal fun MainActivity.loginScreen(parent:LinearLayout){
 ui.space(parent,12)
 val brand=ui.row();brand.addView(CareIcon(this,"shield",CareUi.TEAL).apply{background=ui.shape(CareUi.MINT,16);setPadding(ui.dp(12),ui.dp(12),ui.dp(12),ui.dp(12))},LinearLayout.LayoutParams(ui.dp(50),ui.dp(50)))
 val c=ui.column().apply{setPadding(ui.dp(12),0,0,0)};ui.eyebrow(c,"FAMILYCARE");ui.text(c,"Dành cho người quản lý",12f,CareUi.MUTED);brand.addView(c);parent.addView(brand)
 ui.space(parent,24);ui.hero(parent,"AN TÂM MỖI NGÀY","Gần con hơn.\nAn tâm hơn.","Cùng con xây dựng thói quen số lành mạnh, từng ngày một.","heart")
 ui.heading(parent,if(register)"Bắt đầu cùng gia đình" else "Chào mừng trở lại",if(register)"Tạo tài khoản để thiết lập không gian riêng." else "Đăng nhập để tiếp tục đồng hành cùng con.")
 ui.card(parent){
  val name=if(register)ui.field(this,"Họ và tên",drafts["name"]?:"")else null
  val email=ui.field(this,"Email",drafts["email"]?:"",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
  val password=ui.field(this,"Mật khẩu",type=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
  if(register)ui.text(this,"Tối thiểu 12 ký tự. Dùng mật khẩu riêng cho tài khoản này.",11f,CareUi.MUTED)
  ui.button(this,if(busy)"Đang xác thực…" else if(register)"Tạo tài khoản" else "Đăng nhập",enabled=!busy){
   val e=email.text.toString().trim();val p=password.text.toString();val n=name?.text.toString().trim();drafts["email"]=e;if(n!=null)drafts["name"]=n
   if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){email.error="Nhập email hợp lệ";return@button}
   if(p.length<12){password.error="Mật khẩu cần ít nhất 12 ký tự";return@button}
   if(register&&n.isNullOrBlank()){name?.error="Nhập họ và tên";return@button}
   val endpoint=if(register)"auth/register" else "auth/login"
   val body=JSONObject().put("email",e).put("password",p);if(n!=null)body.put("name",n)
   launch{api.authenticate(endpoint,body)}.then{reply->session.save(reply.cookie);drafts.clear();notice="";refresh()}
  }
  ui.button(this,if(register)"Đã có tài khoản? Đăng nhập" else "Chưa có tài khoản? Đăng ký",false,!busy){drafts["email"]=email.text.toString();register=!register;notice="";render()}
 }
 ui.item(parent,"lock","Riêng tư từ khi bắt đầu","Phiên đăng nhập được mã hóa trên thiết bị.")
}

internal fun MainActivity.familySetup(parent:LinearLayout){
 ui.hero(parent,"KHỞI ĐẦU NHỎ · KẾT NỐI LỚN","Nhà là nơi\nluôn có nhau.","Tạo gia đình hoặc nhận lời mời từ người thân để bắt đầu.","family")
 ui.card(parent){ui.text(this,"Tạo không gian gia đình",19f,CareUi.INK,true);val name=ui.field(this,"Tên gia đình",drafts["family"]?:"")
  ui.button(this,"Tạo gia đình",enabled=!busy){val value=name.text.toString().trim();drafts["family"]=value;if(value.isEmpty()){name.error="Nhập tên gia đình";return@button};launch{api.request("families",JSONObject().put("name",value))}.then{notice="";refresh()}}
 }
 ui.card(parent){ui.item(this,"people","Bạn được mời chăm sóc trẻ?","Nhận lời mời bằng mã do chủ gia đình gửi.");ui.button(this,"Nhận lời mời",false,!busy){acceptInviteForm()}}
 ui.button(parent,"Đăng xuất",false,!busy){signOut()}
}

internal fun MainActivity.childSelector(parent:LinearLayout){
 val kids=children();if(kids.isEmpty())return
 ui.card(parent,pad=12){val r=ui.row();r.addView(CareIcon(this@childSelector,"family",CareUi.TEAL).apply{setPadding(ui.dp(7),ui.dp(7),ui.dp(7),ui.dp(7));background=ui.shape(CareUi.MINT,12)},LinearLayout.LayoutParams(ui.dp(42),ui.dp(42)))
  val col=ui.column().apply{setPadding(ui.dp(12),0,0,0)};ui.text(col,currentChild()?.data()?.optString("name")?:"Chọn trẻ",15f,CareUi.INK,true);ui.text(col,"${roleName()} · ${kids.size} hồ sơ",11f,CareUi.MUTED);r.addView(col,LinearLayout.LayoutParams(0,-2,1f));r.addView(CareIcon(this@childSelector,"chevron",CareUi.MUTED),LinearLayout.LayoutParams(ui.dp(18),ui.dp(18)))
  r.minimumHeight=ui.dp(48);r.setOnClickListener{if(!busy)AlertDialog.Builder(this@childSelector).setTitle("Hồ sơ đang xem").setItems(kids.map{it.data().optString("name")}.toTypedArray()){_,i->switchChild(kids[i].optString("id"))}.show()};addView(r)
 }
}

internal fun MainActivity.overviewScreen(parent:LinearLayout){
 ui.heading(parent,"An tâm, mỗi ngày.","Một góc nhìn rõ ràng về thế giới số của con.")
 if(children().isEmpty()){ui.hero(parent,"CHÀO GIA ĐÌNH MỚI","Hành trình bắt đầu\ntừ sự kết nối.","Thêm hồ sơ của con, sau đó kết nối điện thoại bằng mã ghép riêng.");ui.empty(parent,"family","Thêm thành viên nhỏ","Hồ sơ giúp ba mẹ đặt quy tắc phù hợp với từng trẻ.",if(owner())"Thêm hồ sơ trẻ" else null){childForm()};return}
 childSelector(parent)
 val d=currentDevice()?.data();val events=snapshot?.optJSONArray("events").objects().filter{it.optString("deviceId")==deviceId}
 val usage=events.filter{it.optString("kind")=="usage"}.sumOf{it.optJSONObject("payload")?.optDouble("minutes",0.0)?:0.0}
 val policy=d?.optJSONObject("policy");val limit=policy?.optInt("dailyLimitMinutes",120)?:120
 if(can("usage.read"))ui.card(parent){
  ui.eyebrow(this,"THỜI GIAN SỬ DỤNG · HÔM NAY")
  val ring=CareRing(this@overviewScreen,if(limit>0)(usage/limit).toFloat()else 0f,if(events.any{it.optString("kind")=="usage"})"${usage.toInt()}′" else "—","${if(policy!=null)"hạn mức $limit phút" else "chưa có dữ liệu"}")
  addView(ring,LinearLayout.LayoutParams(-1,ui.dp(206)))
  val bar=ui.row();ui.pill(bar,if(d?.optBoolean("sharingActive")==true)"Đang chia sẻ" else "Chưa bật chia sẻ");addView(bar)
  ui.text(this,if(deviceId.isEmpty())"Kết nối điện thoại để bắt đầu nhận số liệu." else "Thống kê đã nhận từ thiết bị. Khoảng thiếu dữ liệu không có nghĩa là không sử dụng.",11f,CareUi.MUTED)
 }
 val pending=records("time_request").count{it.data().optString("childId")==childId&&it.data().optString("status")=="pending"&&it.data().optLong("expiresAt")>System.currentTimeMillis()}
 if(pending>0&&can("policy.approve"))ui.card(parent,0xFFFFF1DE.toInt()){ui.item(this,"clock","$pending yêu cầu cần ba mẹ","Con đang xin thêm thời gian sử dụng.",CareUi.ORANGE){tab=2;render()}}
 ui.section(parent,"Kết nối của con",if(can("device.enroll"))"+ Ghép máy" else null){pairForm()}
 if(devices().isEmpty())ui.empty(parent,"device","Chưa kết nối thiết bị","Mở Family Care · Con và nhập mã ghép của ba mẹ.",if(can("device.enroll"))"Tạo mã ghép" else null){pairForm()}
 else ui.card(parent){devices().forEach{device->deviceItem(this,device)}}
 if(can("location.read"))locationCard(parent,events)
 if(can("usage.read")&&events.any{it.optString("kind")=="usage"}){
  ui.section(parent,"Ứng dụng đã sử dụng")
  val totals=events.filter{it.optString("kind")=="usage"}.groupBy{it.optJSONObject("payload")?.optString("packageId")?:""}.mapValues{(_,v)->v.sumOf{it.optJSONObject("payload")?.optDouble("minutes")?:0.0}}
  ui.card(parent){totals.entries.sortedByDescending{it.value}.take(5).forEach{ui.item(this,"grid",appName(it.key),"${it.value.toInt()} phút");val p=ProgressBar(this@overviewScreen,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=if(usage>0)(it.value/usage*100).toInt()else 0;progressTintList=android.content.res.ColorStateList.valueOf(CareUi.TEAL)};addView(p,LinearLayout.LayoutParams(-1,ui.dp(4)))}}
 }
}

internal fun MainActivity.deviceItem(parent:LinearLayout,device:JSONObject){
 val d=device.data();val last=d.optLong("lastSeen");val active=d.optString("status")!="revoked";val recent=last>System.currentTimeMillis()-120000
 ui.item(parent,"device",d.optString("name","Điện thoại"),if(!active)"Đã thu hồi kết nối" else "${if(recent)"Vừa đồng bộ" else "Đồng bộ: ${whenText(last)}"} · ${if(d.optBoolean("sharingActive"))"Đang chia sẻ" else "Chưa chia sẻ"}",if(recent&&active)CareUi.TEAL else CareUi.MUTED){if(!busy){deviceId=device.optString("id");detail="device";snapshot?.remove("events");render();refresh(true)}}
}
internal fun MainActivity.appName(pkg:String):String=currentDevice()?.data()?.optJSONArray("installedApps").objects().find{it.optString("packageId")==pkg}?.optString("name")?:pkg

internal fun MainActivity.devicesScreen(parent:LinearLayout){
 ui.heading(parent,"Thiết bị của con","Kết nối rõ ràng. Quy tắc nhất quán.");childSelector(parent)
 if(devices().isEmpty())ui.empty(parent,"device","Kết nối chiếc điện thoại đầu tiên","Một mã ghép riêng, dùng một lần và có hạn 10 phút.",if(can("device.enroll"))"Kết nối thiết bị" else null){pairForm()}
 else{ui.card(parent){devices().forEach{deviceItem(this,it)}};if(can("device.enroll"))ui.button(parent,"+ Kết nối thêm thiết bị",false,!busy){pairForm()}}
}

internal fun MainActivity.deviceScreen(parent:LinearLayout){
 val record=currentDevice()?:run{ui.empty(parent,"device","Chưa chọn thiết bị","Chọn một thiết bị từ danh sách.");return};val d=record.data();val p=d.optJSONObject("policy")
 ui.section(parent,"Chi tiết thiết bị","Quay lại"){detail="";render()}
 ui.hero(parent,d.optString("platform","ANDROID"),d.optString("name","Điện thoại của con"),"Đồng bộ: ${whenText(d.optLong("lastSeen"))}","device")
 ui.card(parent){ui.pill(this,if(d.optString("status")=="revoked")"Đã thu hồi" else if(d.optBoolean("sharingActive"))"Đang chia sẻ" else "Chia sẻ đã dừng")
  ui.item(this,"shield","Khả năng quản lý",when(d.optString("managementMode")){"device_owner"->"Máy được quản trị (Device Owner)";"profile_owner"->"Quản lý trong hồ sơ công việc";else->"Cài thông thường · chưa có quyền chặn app"})
  ui.item(this,"refresh","Trạng thái quy tắc",if(p==null)"Bạn chưa có quyền xem quy tắc" else if(d.optInt("appliedPolicyVersion",-1)==p.optInt("version"))"Đã áp dụng phiên bản ${p.optInt("version")}" else "Chờ thiết bị xác nhận phiên bản ${p.optInt("version")}")
  if(p!=null){ui.divider(this);ui.item(this,"shield","Chia sẻ dữ liệu do phụ huynh quyết định",if(p.optBoolean("sharingEnabled",true))"Chính sách: bật chia sẻ · thực tế theo quyền Android" else "Chính sách: tạm dừng dữ liệu · tiếp tục quản lý")
   if(can("policy.write"))ui.button(this,if(p.optBoolean("sharingEnabled",true))"Tạm dừng chia sẻ dữ liệu" else "Bật chia sẻ dữ liệu",false,!busy){val enabled=!p.optBoolean("sharingEnabled",true);confirm(if(enabled)"Bật chia sẻ dữ liệu?" else "Tạm dừng chia sẻ dữ liệu?","Áp dụng cho ${d.optString("name")} khi thiết bị đồng bộ. Kênh nhận lệnh và quy tắc vẫn hoạt động; các quyền Android vẫn phải được cấp."){savePolicy(record,JSONObject(p.toString()).put("sharingEnabled",enabled))}}
  }
  if(d.optString("policyError").isNotBlank()&&d.optString("policyError")!="null")ui.text(this,d.optString("policyError"),12f,CareUi.RED)
 }
 if(p!=null&&(can("policy.read")||can("policy.write"))){
  ui.section(parent,"Thói quen số")
  ui.card(parent){ui.item(this,"clock","${p.optInt("dailyLimitMinutes")} phút mỗi ngày","Múi giờ: ${p.optString("timezone")}",action=if(can("policy.write")){{policyForm(record)}}else null)
   ui.divider(this);ui.item(this,"book","Lịch học & giờ ngủ","${p.optJSONArray("schedules")?.length()?:0} lịch tập trung",action=if(can("policy.write")){{scheduleForm(record)}}else null)
   p.optJSONArray("schedules").objects().forEach{ui.text(this,"${it.optString("name")} · ${it.optString("start")}–${it.optString("end")}",12f,CareUi.MUTED)}
   ui.divider(this);ui.item(this,"grid","Giới hạn ứng dụng","${p.optJSONArray("blockedPackages")?.length()?:0} app bị hạn chế",action=if(can("policy.write")){{appPolicyForm(record)}}else null)
  }
 }
 val cap=d.optJSONObject("capabilities")?:JSONObject()
 ui.section(parent,"Thao tác thiết bị")
 ui.card(parent){
  if(can("location.refresh"))ui.button(this,"Yêu cầu vị trí mới",enabled=!busy&&cap.optString("location_refresh",cap.optString("location"))=="supported"){confirm("Cập nhật vị trí?","Gửi yêu cầu tới ${d.optString("name")}. Chờ thiết bị lấy vị trí và xác nhận."){mutate("devices/${record.optString("id")}/commands",JSONObject().put("type","REFRESH_LOCATION"),permission="location.refresh")}}
  if(can("command.lock"))ui.button(this,"Khóa màn hình",false,!busy&&cap.optString("lock")=="supported"){confirm("Khóa ${d.optString("name")}?","Thiết bị cần quyền quản trị Android. Lệnh không đổi mã mở khóa."){mutate("devices/${record.optString("id")}/commands",JSONObject().put("type","LOCK_SCREEN"),permission="command.lock")}}
  if(can("policy.write")&&d.optString("uninstallProtection")!="enabled")ui.button(this,"Bật bảo vệ chống gỡ",false,!busy&&cap.optString("uninstall_protection")=="supported"){confirm("Bật bảo vệ chống gỡ?","Áp dụng cho ${d.optString("name")}. Android cần xác nhận quyền quản trị thiết bị; chỉ yêu cầu gỡ đã được phụ huynh duyệt mới giải phóng bảo vệ."){mutate("devices/${record.optString("id")}/commands",JSONObject().put("type","ENABLE_UNINSTALL_PROTECTION"),permission="policy.write")}}
  ui.text(this,"Chức năng chưa được Android cấp quyền sẽ không thể thực hiện.",11f,CareUi.MUTED)
  if(can("device.revoke")&&d.optString("status")!="revoked")ui.button(this,"Thu hồi kết nối",false,!busy){confirm("Thu hồi ${d.optString("name")}?","Thiết bị sẽ không còn quyền gửi dữ liệu vào gia đình này. Đây không phải thao tác gỡ ứng dụng."){mutate("devices/${record.optString("id")}/revoke",JSONObject(),permission="device.revoke")}}
 }
 val commands=records("command").filter{it.data().optString("deviceId")==deviceId}.sortedByDescending{it.optLong("createdAt")}
 if(commands.isNotEmpty()){ui.section(parent,"Lịch sử thực thi");ui.card(parent){commands.take(8).forEach{val c=it.data();val state=if(c.optLong("expiresAt",Long.MAX_VALUE)<System.currentTimeMillis()&&c.optString("status") in listOf("queued","sent"))"expired" else c.optString("status");ui.item(this,"refresh",mapOf("SYNC_POLICY" to "Cập nhật quy tắc","LOCK_SCREEN" to "Khóa màn hình","REFRESH_LOCATION" to "Lấy vị trí","ALLOW_REMOVAL" to "Cho phép gỡ")[c.optString("type")]?:"Lệnh thiết bị",stateLabel(state)+" · "+whenText(it.optLong("createdAt")))}}}
 if(can("location.read"))locationCard(parent,snapshot?.optJSONArray("events").objects().filter{it.optString("deviceId")==deviceId})
}

internal fun MainActivity.locationCard(parent:LinearLayout,events:List<JSONObject>){
 val event=events.filter{it.optString("kind")=="location"}.maxByOrNull{it.optLong("capturedAt")}
 ui.section(parent,"Vị trí gần nhất")
 ui.card(parent){if(event==null){ui.item(this,"pin","Chưa nhận được vị trí","Con cần cấp quyền vị trí và bật chia sẻ.")}else{val p=event.optJSONObject("payload")?:JSONObject();ui.item(this,"pin","${"%.5f".format(p.optDouble("lat"))}, ${"%.5f".format(p.optDouble("lng"))}","${whenText(event.optLong("capturedAt"))} · Sai số ${p.optDouble("accuracy").toInt()} m")
  if(p.optBoolean("mock"))ui.pill(this,"Vị trí mô phỏng",CareUi.ORANGE)
  else if(!p.has("mock"))ui.pill(this,"Nguồn vị trí chưa được xác nhận",CareUi.ORANGE)
  if(p.has("provider"))ui.text(this,"Nguồn Android: ${p.optString("provider")}",11f,CareUi.MUTED)
  if(System.currentTimeMillis()-event.optLong("capturedAt")>120000)ui.pill(this,"Vị trí đã cũ · cần cập nhật",CareUi.ORANGE)
  ui.text(this,"Vị trí được ghi nhận tại thời điểm trên, có thể không phải vị trí hiện tại.",11f,CareUi.MUTED)
  ui.button(this,"Mở vị trí trên bản đồ",false){confirm("Mở ứng dụng bản đồ?","Tọa độ sẽ được chuyển cho ứng dụng bản đồ bạn chọn."){try{startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("geo:${p.optDouble("lat")},${p.optDouble("lng")}?q=${p.optDouble("lat")},${p.optDouble("lng")}")))}catch(_:Exception){toast("Thiết bị chưa có ứng dụng bản đồ.")}}}
 }}
}

internal fun stateLabel(s:String):String=mapOf("pending" to "Đang chờ","requested" to "Chờ chủ gia đình duyệt","active" to "Đang hoạt động","approved" to "Đã duyệt","rejected" to "Đã từ chối","revoked" to "Đã thu hồi","queued" to "Đang chờ gửi","sent" to "Đã gửi","acknowledged" to "Thiết bị đã nhận","acked" to "Thiết bị đã nhận","applied" to "Đã thực thi","failed" to "Thực thi thất bại","expired" to "Đã hết hạn","released" to "Đã giải phóng","canceled" to "Đã hủy","resolved" to "Đã xử lý")[s]?:s

internal fun MainActivity.notificationsScreen(parent:LinearLayout){
 ui.heading(parent,"Điều cần quan tâm","Lắng nghe con, phản hồi đúng lúc.");childSelector(parent)
 val rows=(records("time_request")+records("removal_request")+records("alert")).filter{it.data().optString("childId")==childId}.sortedByDescending{it.optLong("createdAt")}
 if(rows.isEmpty())ui.empty(parent,"bell","Mọi thứ đang yên bình","Yêu cầu và cảnh báo được phép xem sẽ xuất hiện tại đây khi máy chủ nhận được.")
 rows.forEach{r->val d=r.data();val kind=r.optString("kind");val pending=d.optString("status")=="pending"&&d.optLong("expiresAt",Long.MAX_VALUE)>System.currentTimeMillis()
  ui.card(parent){ui.pill(this,if(kind=="alert")"CẢNH BÁO" else "YÊU CẦU TỪ CON",if(kind=="alert")CareUi.ORANGE else CareUi.TEAL)
   ui.text(this,when(kind){"time_request"->"Con xin thêm ${d.optInt("minutes")} phút";"removal_request"->"Con xin gỡ ứng dụng";else->if(d.optString("type")=="sos")"Con đang cần ba mẹ" else "Thông báo an toàn"},18f,CareUi.INK,true)
   ui.text(this,d.optString("reason",d.optString("message",d.optString("description","Mở thiết bị để kiểm tra thêm trạng thái."))),13f,CareUi.MUTED)
   ui.text(this,whenText(r.optLong("createdAt")),11f,CareUi.MUTED)
   if(kind!="alert")ui.pill(this,stateLabel(if(d.optLong("expiresAt",Long.MAX_VALUE)<System.currentTimeMillis()&&d.optString("status")=="pending")"expired" else d.optString("status")))
   val allowed=if(kind=="removal_request")owner() else can("policy.approve")
   if(kind!="alert"&&pending&&allowed){ui.button(this,if(kind=="time_request")"Cho phép thêm giờ" else "Duyệt yêu cầu gỡ",enabled=!busy){decision(r,true)};ui.button(this,"Từ chối yêu cầu",false,!busy){decision(r,false)}}
   if(kind=="alert"&&can("alerts.resolve")&&d.optString("status")!="resolved")ui.button(this,"Đánh dấu đã xử lý",false,!busy){mutate("alerts/${r.optString("id")}/resolve",JSONObject(),permission="alerts.resolve")}
  }
 }
 ui.text(parent,"Thông báo được cập nhật khi app đang mở; chưa có thông báo đẩy khi app đóng.",11f,CareUi.MUTED)
}

internal fun MainActivity.familyScreen(parent:LinearLayout){
 ui.heading(parent,"Gia đình & quyền truy cập","Đúng người, đúng quyền, đúng thời điểm.")
 val user=snapshot?.optJSONObject("user")?:JSONObject()
 ui.card(parent){ui.item(this,"family",user.optString("displayName","Tài khoản"),user.optString("email"));ui.pill(this,roleName());ui.text(this,"Quyền được máy chủ kiểm tra cho từng trẻ và từng thao tác.",12f,CareUi.MUTED)}
 ui.section(parent,"Những thành viên nhỏ",if(owner())"+ Thêm trẻ" else null){childForm()}
 ui.card(parent){children().forEach{val d=it.data();ui.item(this,"heart",d.optString("name"),"${d.optInt("age")} tuổi · ${d.optString("school","Chưa thêm trường học")}"){if(can("child.write",it.optString("id")))childForm(it)else switchChild(it.optString("id"))}}}
 if(owner()){
  ui.section(parent,"Người đồng hành","+ Mời"){caregiverForm()}
  val invitations=records("invitation")
  if(invitations.isEmpty())ui.empty(parent,"people","Chia sẻ trách nhiệm chăm sóc","Cấp quyền cho đúng trẻ, đúng lịch. Chỉ chủ gia đình được quản lý lời mời.","Mời người chăm sóc"){caregiverForm()}
  else ui.card(parent){invitations.forEach{r->val d=r.data();ui.item(this,"people",d.optString("name"),"${d.optString("email")}\n${stateLabel(d.optString("status"))} · Hết hạn ${whenText(d.optLong("expiresAt"))}")
   ui.text(this,"Quyền: ${d.optJSONArray("permissions").strings().joinToString(", "){permissionLabel(it)}}",11f,CareUi.MUTED)
   val schedule=d.optJSONObject("schedule");if(schedule!=null)ui.text(this,"Lịch: ${schedule.optString("start")}–${schedule.optString("end")} · ${schedule.optJSONArray("days").strings().joinToString(", "){dayLabel(it.toIntOrNull()?:0)}}",11f,CareUi.MUTED)
   if(d.optString("status")=="requested")ui.button(this,"Phê duyệt tham gia",enabled=!busy){confirm("Cho phép tham gia?","${d.optString("email")} sẽ nhận đúng các quyền trong lời mời."){mutate("caregivers/${r.optString("id")}/approve",JSONObject())}}
   if(d.optString("status")!="revoked")ui.button(this,"Thu hồi quyền",false,!busy){confirm("Thu hồi quyền chăm sóc?","Người này sẽ không còn quyền theo lời mời này."){mutate("caregivers/${r.optString("id")}/revoke",JSONObject())}}
   ui.divider(this)
  }}
  ui.card(parent){ui.item(this,"shield","Nhật ký quản trị","Xem các thay đổi và người thực hiện."){detail="audit";render()}}
 }
 ui.card(parent){ui.item(this,"people","Nhận thêm lời mời","Tham gia gia đình bằng mã mời."){acceptInviteForm()};ui.divider(this);ui.item(this,"logout","Đăng xuất","Xóa phiên đăng nhập trên thiết bị.",CareUi.RED){signOut()}}
}
internal fun MainActivity.auditScreen(parent:LinearLayout){
 ui.section(parent,"Nhật ký quản trị","Quay lại"){detail="";render()}
 if(!owner()){ui.empty(parent,"lock","Giới hạn truy cập","Chỉ chủ gia đình được xem nhật ký.");return}
 ui.card(parent){val logs=records("audit").sortedByDescending{it.optLong("createdAt")};if(logs.isEmpty())ui.text(this,"Chưa có thao tác quản trị.",13f,CareUi.MUTED)
  logs.take(100).forEach{val d=it.data();ui.item(this,"shield",d.optString("action"),"${d.optString("actor")} · ${whenText(it.optLong("createdAt"))}")}}
}
internal fun dayLabel(day:Int)=listOf("CN","T2","T3","T4","T5","T6","T7").getOrElse(day){"?"}
internal fun permissionLabel(p:String)=mapOf("child.read" to "Xem hồ sơ","device.read" to "Xem thiết bị","location.read" to "Xem vị trí","usage.read" to "Xem sử dụng","alerts.read" to "Xem cảnh báo","alerts.resolve" to "Xử lý cảnh báo","policy.read" to "Xem quy tắc","policy.write" to "Sửa quy tắc","policy.approve" to "Duyệt thêm giờ","device.enroll" to "Ghép thiết bị","device.revoke" to "Thu hồi thiết bị","command.lock" to "Khóa màn hình","location.refresh" to "Yêu cầu vị trí","child.write" to "Sửa hồ sơ")[p]?:p
