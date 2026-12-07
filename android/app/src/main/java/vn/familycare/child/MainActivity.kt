package vn.familycare.child

import android.Manifest
import android.app.*
import android.app.admin.DevicePolicyManager
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.*
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors
import vn.familycare.ui.CareUi
import vn.familycare.ui.CareIcon
import vn.familycare.ui.CareRing

class MainActivity:Activity() {
 private val ui by lazy { CareUi(this,Color.rgb(0,128,113)) }
 private lateinit var store:SecureStore
 private lateinit var content:LinearLayout
 private val handler=Handler(Looper.getMainLooper())
 private val drafts=mutableMapOf<String,String>()
 private val buttons=mutableListOf<Button>()
 private val live=mutableListOf<()->Unit>()
 private var tab=0
 private var busy=false
 private var operationVersion=0L
 private var resumed=false
 private var presentation=""
 private var notice=""
 private var message:TextView?=null
 private var scrollView:ScrollView?=null
 private var renderedTab=-1
 private val scrollPositions=mutableMapOf<Int,Int>()
 private val green=Color.rgb(0,128,113)
 private val ink=CareUi.INK
 private val muted=CareUi.MUTED
 private val pulse=object:Runnable{override fun run(){if(busy!=ChildWork.busy||operationVersion!=ChildWork.version){busy=ChildWork.busy;operationVersion=ChildWork.version;notice=ChildWork.result;render()}else if(presentation!=uiState())render() else live.forEach{it()};handler.postDelayed(this,750)}}
 private fun uiState()="${paired()}:${store.get("sharing")}:${SyncService.running}:${AndroidPermissionSnapshot.read(this,store)}:${policy().optInt("version")}"
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
 private fun paired()=store.token()!=null
 private fun policy()=JSONObject(store.get("policy") ?: "{}")
 private fun date(value:Long)=if(value<=0)"Chưa có" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,java.util.Locale.forLanguageTag("vi-VN")).format(Date(value))
 private fun shape(color:Int,radius:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);store=SecureStore(this)
  tab=savedInstanceState?.getInt("tab") ?: 0
  savedInstanceState?.getBundle("drafts")?.let{b->b.keySet().forEach{k->drafts[k]=b.getString(k) ?: ""}}
  window.statusBarColor=CareUi.BG;window.navigationBarColor=Color.WHITE
  window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
 }
 override fun onResume(){super.onResume();resumed=true;busy=ChildWork.busy;if(operationVersion!=ChildWork.version){operationVersion=ChildWork.version;notice=ChildWork.result};refreshManagedSession();render();handler.removeCallbacks(pulse);handler.post(pulse)}
 override fun onPause(){resumed=false;handler.removeCallbacks(pulse);super.onPause()}
 override fun onSaveInstanceState(outState:Bundle){outState.putInt("tab",tab);outState.putBundle("drafts",Bundle().apply{drafts.forEach{(k,v)->putString(k,v)}});super.onSaveInstanceState(outState)}
 override fun onDestroy(){handler.removeCallbacks(pulse);super.onDestroy()}
 private fun text(parent:LinearLayout,value:String,size:Float=15f,color:Int=ink,bold:Boolean=false):TextView=ui.text(parent,value,size,color,bold)
 private fun liveText(parent:LinearLayout,value:()->String,size:Float=15f,color:Int=muted){val view=text(parent,value(),size,color);live.add{view.text=value()}}
 private fun card(title:String,body:LinearLayout.()->Unit){
  ui.card(content){text(this,title,17f,ink,true);ui.space(this,6);body()}
 }
 private fun button(parent:LinearLayout,label:String,primary:Boolean=false,enabled:Boolean=true,always:Boolean=false,action:()->Unit):Button=ui.button(parent,label,primary,enabled&&(!busy||always)){
  try{action()}catch(e:Exception){show(e.message ?: "Không thực hiện được thao tác.")}
 }.also{if(enabled&&!always)buttons.add(it)}
 private fun input(parent:LinearLayout,key:String,label:String,type:Int=InputType.TYPE_CLASS_TEXT,initial:String=""):EditText {
  return ui.field(parent,label,drafts[key] ?: initial,type).apply{
   filters=arrayOf(InputFilter.LengthFilter(if(key=="server")500 else if(key=="code")200 else 500))
   addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){drafts[key]=s.toString()};override fun afterTextChanged(s:Editable?){}})
  }
 }
 private fun show(value:String){notice=value;message?.text=value;Toast.makeText(this,value,Toast.LENGTH_LONG).show()}
 private fun async(action:()->String){
  if(ChildWork.busy)return
  ChildWork.submit{try{action()}catch(e:DeviceRevokedException){DeviceSession.revoke(applicationContext,e.message ?: "Thiết bị đã bị thu hồi.");stopService(Intent(applicationContext,SyncService::class.java));e.message ?: "Thiết bị đã bị thu hồi."}catch(e:Exception){when(e){is java.net.SocketTimeoutException->"Kết nối quá lâu. Chưa xác nhận thành công; hãy thử lại.";is java.io.IOException->"Chưa kết nối được máy chủ. Kiểm tra mạng và địa chỉ, rồi thử lại.";else->e.message ?: "Chưa thực hiện được. Hãy thử lại."}}}
  busy=ChildWork.busy;render()
 }
 private fun render(){
  if(!::store.isInitialized)return
  scrollView?.let{scrollPositions[renderedTab]=it.scrollY}
  renderedTab=if(paired())tab else -1
  presentation=uiState()
  live.clear();buttons.clear()
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(CareUi.BG)}
  root.setOnApplyWindowInsetsListener{view,insets->view.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom);insets}
  val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  header.setPadding(dp(22),dp(18),dp(22),dp(8))
  val brand=ui.row();val brandText=ui.column();ui.eyebrow(brandText,"FAMILYCARE  /  CON");text(brandText,if(paired())listOf("Ngày mới cùng con","Quy tắc của gia đình","Ba mẹ luôn ở đây","Thiết bị của con")[tab] else "Chào con, làm quen nhé!",23f,ink,true)
  brand.addView(brandText,LinearLayout.LayoutParams(0,-2,1f));brand.addView(CareIcon(this,"heart",green).apply{background=ui.shape(CareUi.MINT,16);setPadding(dp(12),dp(12),dp(12),dp(12))},LinearLayout.LayoutParams(dp(48),dp(48)));header.addView(brand)
  root.addView(header)
  message=text(root,if(busy)"Đang xử lý…" else if(notice.isNotEmpty())notice else store.get("status") ?: "Cùng ba mẹ thiết lập để bắt đầu.",13f,green)
  message?.setPadding(dp(22),dp(4),dp(22),dp(8))
  val scroll=ScrollView(this).apply{isFillViewport=true}
  scrollView=scroll
  content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(22),dp(10),dp(22),dp(18))};scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(!paired())pairing() else {
   when(tab){0->home();1->rules();2->help();else->settings()}
   root.addView(ui.navigation(listOf("Hôm nay","Quy tắc","Gia đình","Thiết bị"),listOf("home","book","heart","device"),tab){tab=it;notice="";render()})
  }
  setContentView(root)
  val offset=scrollPositions[renderedTab]?:0
  if(offset>0)scroll.post{scroll.scrollTo(0,offset)}
 }
 private fun pairing(){
  ui.hero(content,"MỘT KẾT NỐI · NHIỀU YÊU THƯƠNG","Thế giới số nhỏ.\nGia đình luôn bên.","Cùng ba mẹ tạo những thói quen tốt. Mỗi ngày, một chút trưởng thành.","heart")
  card("Chào con!"){
   text(this,"Điện thoại được ba mẹ quản lý sau khi ghép. Ba mẹ quyết định quy tắc và chế độ chia sẻ. Vị trí, thời gian sử dụng và nhật ký gọi vẫn cần cấp từng quyền Android; app luôn hiển thị trạng thái quản lý.",15f,muted)
   if(!store.get("status").isNullOrEmpty())text(this,store.get("status")!!,14f,green)
   if(store.get("recoveryRequired")=="true")text(this,"Thiết bị còn trạng thái quản lý cần ba mẹ hoặc quản trị viên kiểm tra trước khi ghép lại.",14f)
   if(store.get("recoveryRequired")=="true")button(this,"Kiểm tra sau khi đã phục hồi quản lý"){async{synchronized(SyncEngine.guard){DeviceSession.verifyRecovery(applicationContext)}}}
  }
  card("Ghép điện thoại"){
   ui.pill(this,"BƯỚC 1 / 2 · KẾT NỐI GIA ĐÌNH")
   val name=input(this,"deviceName","Tên điện thoại",initial=Build.MODEL)
   val code=input(this,"code","Mã ghép do ba mẹ tạo",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS)
   text(this,"Ba mẹ mở Thiết bị của con → tạo mã ghép. Mã dùng một lần, có hạn 10 phút.",13f,muted)
   button(this,"Kết nối với gia đình",true){val url=BuildConfig.BACKEND_URL;val pairing=code.text.toString().trim();val deviceName=name.text.toString().trim();async{
    synchronized(SyncEngine.guard){check(store.token()==null){"Thiết bị đã được ghép."};check(store.get("recoveryRequired")!="true"){"Nhờ ba mẹ xử lý trạng thái quản lý cũ trước khi ghép lại."};check(deviceName.length in 1..100&&pairing.isNotEmpty()){ "Nhập tên điện thoại và mã ghép." }
    val canonical=ChildRules.serverUrl(url,BuildConfig.DEBUG)
    val result=JSONObject(DeviceApi(canonical).request("device/enroll",JSONObject().put("code",pairing).put("name",deviceName).put("platform","Android")))
    store.clear();store.put("server",canonical);store.put("deviceId",result.getString("deviceId"));store.put("deviceName",deviceName);store.put("policy",result.getJSONObject("policy").toString());store.put("sharing","false");store.saveToken(result.getString("token"));drafts.remove("code");tab=3
    runOnUiThread{refreshManagedSession()}
    "Đã kết nối! Nhờ ba mẹ thiết lập các quyền Android còn thiếu."
   }} }
  }
 }
 private fun home(){
  ui.hero(content,"HÔM NAY LÀ MỘT NGÀY ĐẸP","Học một chút.\nChơi thật vui.","Giữ cân bằng mỗi ngày, và nhớ dành thời gian cho những điều con thích.","book")
  card("Nhịp số hôm nay"){
   val telemetry=Telemetry(this@MainActivity,store);val p=policy();val totals=telemetry.totals(p);val used=totals.keys().asSequence().sumOf{totals.optDouble(it,0.0)}
   val limit=p.optInt("dailyLimitMinutes",0)
   val ring=CareRing(this@MainActivity,if(limit>0)(used/limit).toFloat()else 0f,if(telemetry.usageAllowed())"${used.toInt()}′" else "—",if(telemetry.usageAllowed())"đã quan sát hôm nay" else "chưa cấp quyền",green)
   addView(ring,LinearLayout.LayoutParams(-1,dp(210)))
   live.add{val nowPolicy=policy();val totalsNow=Telemetry(this@MainActivity,store).totals(nowPolicy);val minutes=totalsNow.keys().asSequence().sumOf{totalsNow.optDouble(it,0.0)};val cap=nowPolicy.optInt("dailyLimitMinutes",0);ring.fraction=if(cap>0)(minutes/cap).toFloat()else 0f;ring.value=if(telemetry.usageAllowed())"${minutes.toInt()}′" else "—";ring.caption=if(telemetry.usageAllowed())"đã quan sát hôm nay" else "chưa cấp quyền";ring.contentDescription="${ring.value}, ${ring.caption}";ring.invalidate()}
   liveText(this,{"Hạn mức gia đình: ${policy().optInt("dailyLimitMinutes")} phút / ngày"},13f,green)
   liveText(this,{"Đang chờ gửi: ${Telemetry(this@MainActivity,store).pendingCount()} sự kiện"},12f,muted)
   text(this,"Chỉ tính thời gian quan sát được sau khi cấp quyền Android. Phút thưởng và quy tắc chi tiết nằm trong mục Quy tắc.",12f,muted)
   button(this,"Xem quy tắc & xin thêm giờ",true){tab=1;render()}
  }
  card("Kết nối gia đình"){
   liveText(this,{if(SyncService.running&&store.get("sharing")=="true")"● Đang bật chia sẻ" else "○ Đang dừng chia sẻ"},18f,green)
   text(this,store.get("deviceName") ?: Build.MODEL,14f)
   liveText(this,{"Đồng bộ thành công gần nhất: ${date(store.get("lastSync")?.toLongOrNull() ?: 0)}"})
   liveText(this,{store.get("status") ?: "Chưa đồng bộ."},13f)
   button(this,"Đồng bộ ngay",true){async{SyncEngine(applicationContext).sync()}}
   text(this,"Chế độ chia sẻ do ba mẹ quyết định. Con có thể xem trạng thái quyền trong mục Thiết bị.",12f,muted)
  }
  locationCard()
 }
 private fun locationCard(){
  val permissions=AndroidPermissionSnapshot.read(this,store)
  card("Vị trí từ Android"){
   liveText(this,{
    val location=JSONObject(store.get("lastLocation")?:"{}")
    if(!location.has("lat"))"Chưa nhận được tọa độ. Cấp quyền và bật Vị trí/GPS để lấy vị trí từ điện thoại."
    else "${location.optDouble("lat")}, ${location.optDouble("lng")}\n${date(location.optLong("capturedAt"))} · Sai số ±${location.optDouble("accuracy").toInt()} m\nNguồn: ${location.optString("provider","Android")} · ${if(location.optBoolean("mock"))"MÔ PHỎNG / EMULATOR" else "Vị trí thiết bị"}${if(System.currentTimeMillis()-location.optLong("capturedAt")>120000)"\nVị trí đã cũ · cần cập nhật lại" else ""}"
   },14f)
   liveText(this,{store.get("locationStatus")?:"Đang chờ vị trí từ Android."},13f,green)
   if(Build.MODEL.contains("sdk",true)||Build.FINGERPRINT.contains("generic",true))text(this,"Emulator không có GPS vật lý. Tọa độ do emulator cung cấp được ghi rõ là mô phỏng; không phải vị trí thật của máy tính.",12f,muted)
   button(this,"Lấy và gửi vị trí hiện tại",true,store.get("sharing")=="true"&&permissions.location&&permissions.locationOn){async{ChildActions(applicationContext).shareLocation()}}
   if(!permissions.location)text(this,"Còn thiếu quyền vị trí Android.",12f,muted)
   else if(!permissions.locationOn)text(this,"Quyền đã cấp nhưng Vị trí/GPS hệ thống đang tắt.",12f,muted)
   else if(store.get("sharing")!="true")text(this,"Chờ chính sách chia sẻ của ba mẹ và quyền thông báo được hoàn tất.",12f,muted)
  }
 }
 private fun label(pkg:String):String=try{packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg,0)).toString()}catch(_:PackageManager.NameNotFoundException){pkg}
 private fun names(array:JSONArray?):String=(0 until (array?.length() ?: 0)).joinToString(", "){label(array!!.getString(it))}.ifEmpty{"Không có"}
 private fun rules(){
  val p=policy();val telemetry=Telemetry(this,store)
  card("Thỏa thuận hôm nay"){
   val zone=try{java.time.ZoneId.of(p.optString("timezone","Asia/Ho_Chi_Minh"))}catch(_:Exception){java.time.ZoneId.of("Asia/Ho_Chi_Minh")}
   val today=java.time.LocalDate.now(zone).toString();val limit=PolicyRules.dailyLimit(p.optDouble("dailyLimitMinutes",120.0),p.optDouble("allowanceMinutes",0.0),p.optString("allowanceDate"),today)
   text(this,"${limit.toInt()} phút / ngày",28f,green,true)
   text(this,"Quy tắc phiên bản ${p.optInt("version")} · ${zone.id}",13f,muted)
   val error=store.get("policyError")
   text(this,if(!PolicyEnforcer(this@MainActivity,store).supported())"Máy cài thông thường: xem quy tắc; Android chưa cho phép app chặn ứng dụng hoặc thực thi hạn mức." else if(error.isNullOrEmpty())"Phiên bản đã thực thi: ${store.get("appliedVersion") ?: "chưa xác nhận"}" else "Chưa thực thi được: $error",14f)
   if(p.optLong("restrictedUntil")>System.currentTimeMillis())text(this,"Tạm dừng giải trí đến ${date(p.optLong("restrictedUntil"))}",14f)
  }
  card("Ứng dụng và lịch tập trung"){
   text(this,"App thiết yếu: ${names(p.optJSONArray("essentialPackages"))}",14f)
   text(this,"App bị hạn chế: ${names(p.optJSONArray("blockedPackages"))}",14f)
   val limits=p.optJSONObject("appLimits") ?: JSONObject()
   limits.keys().forEach{pkg->text(this,"${label(pkg)}: ${limits.optInt(pkg)} phút/ngày",14f)}
   val schedules=p.optJSONArray("schedules") ?: JSONArray()
   if(schedules.length()==0)text(this,"Chưa có lịch tập trung.",14f,muted)
   for(i in 0 until schedules.length()){
    val s=schedules.getJSONObject(i);val days=s.optJSONArray("days") ?: JSONArray()
    val dayLabels=listOf("CN","T2","T3","T4","T5","T6","T7")
    text(this,"${s.optString("name","Lịch tập trung")} · ${s.optString("start")}–${s.optString("end")}\n${(0 until days.length()).map{dayLabels.getOrElse(days.optInt(it)){"?"}}.joinToString(", ")}\nCho phép: ${names(s.optJSONArray("allowedPackages"))}",14f)
   }
  }
  card("Ứng dụng con đã dùng"){
   val totals=telemetry.totals(p);val packages=totals.keys().asSequence().sortedByDescending{totals.optDouble(it,0.0)}.toList()
   if(packages.isEmpty())text(this,"Chưa có thống kê từ lúc bắt đầu chia sẻ.",14f,muted)
   packages.take(30).forEach{pkg->text(this,"${label(pkg)} · ${"%.1f".format(totals.optDouble(pkg,0.0))} phút",14f)}
  }
  card("Xin thêm thời gian"){
   val choices=Spinner(this@MainActivity).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("5 phút","15 phút","30 phút"));setSelection(drafts["minutes"]?.toIntOrNull() ?: 1)}
   choices.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){drafts["minutes"]=position.toString()};override fun onNothingSelected(p:AdapterView<*>?){} };addView(choices)
   val reason=input(this,"timeReason","Con cần thêm giờ để làm gì?")
   button(this,"Gửi yêu cầu cho ba mẹ",true){val minutes=listOf(5,15,30)[choices.selectedItemPosition];val why=reason.text.toString();async{ChildActions(applicationContext).timeRequest(minutes,why)}}
   history(this,"timeHistory")
   button(this,"Cập nhật phản hồi"){async{ChildActions(applicationContext).refreshHistory()}}
  }
 }
 private fun history(parent:LinearLayout,key:String){
  val rows=JSONArray(store.get(key) ?: "[]")
  if(rows.length()==0)text(parent,"Chưa tải được lịch sử. Bấm cập nhật để xem.",13f,muted)
  for(i in 0 until minOf(10,rows.length())){
   val row=rows.getJSONObject(i);val d=row.optJSONObject("data") ?: row
   val status=if(d.optLong("expiresAt",Long.MAX_VALUE)<System.currentTimeMillis()&&d.optString("status") in listOf("pending","approved"))"expired" else d.optString("status")
   val state=mapOf("pending" to "Đang chờ", "approved" to "Đã duyệt", "rejected" to "Đã từ chối", "released" to "Đã giải phóng", "failed" to "Chưa thực hiện được", "expired" to "Hết hạn")[status] ?: status
   text(parent,"${if(key=="timeHistory")"${d.optInt("minutes")} phút · " else ""}$state\n${d.optString("reason")}\n${date(row.optLong("createdAt"))}",13f,muted)
  }
 }
 private fun help(){
  card("Con cần giúp đỡ"){
   text(this,"SOS gửi thông báo đến tài khoản ba mẹ khi có mạng. Ba mẹ cần mở ứng dụng để nhận; đây không phải cuộc gọi khẩn cấp.",15f,muted)
   val msg=input(this,"sosMessage","Lời nhắn cho ba mẹ (không bắt buộc)")
   button(this,"Gửi SOS cho ba mẹ",true){val value=msg.text.toString();AlertDialog.Builder(this@MainActivity).setTitle("Gửi SOS?").setMessage("Gửi lời nhắn nhờ ba mẹ hỗ trợ qua Family Care.").setNegativeButton("Quay lại",null).setPositiveButton("Gửi SOS"){_,_->async{ChildActions(applicationContext).sos(value)}}.show()}
   liveText(this,{"SOS được máy chủ nhận gần nhất: ${date(store.get("lastSos")?.toLongOrNull() ?: 0)}"},13f)
  }
  card("Gọi ba mẹ"){
   val phone=input(this,"phone","Số điện thoại ba mẹ",InputType.TYPE_CLASS_PHONE,store.get("parentPhone") ?: "")
   button(this,"Mở điện thoại để gọi",true){val number=phone.text.toString().trim();check(number.isNotEmpty()){ "Nhập số điện thoại ba mẹ." };store.put("parentPhone",number);open(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null)))}
   text(this,"Con xác nhận cuộc gọi trong ứng dụng Điện thoại. Không cần cấp quyền gọi trực tiếp cho Family Care.",13f,muted)
  }
 }
 private fun open(intent:Intent){try{startActivity(intent)}catch(_:ActivityNotFoundException){show("Thiết bị không có ứng dụng hỗ trợ. Mở Cài đặt Android để thực hiện.")}}
 private fun settings(){
  val telemetry=Telemetry(this,store)
  val permission=AndroidPermissionSnapshot.read(this,store)
  card("Thiết bị được ba mẹ quản lý"){
   text(this,"Ba mẹ quyết định quy tắc và bật/tắt chia sẻ từ app quản lý. Điện thoại chỉ gửi dữ liệu theo quyền Android đã cấp; không đọc tin nhắn hay ghi âm. Con không thể tự dừng chia sẻ hoặc gỡ ghép trong app.",14f,muted)
   liveText(this,{if(store.get("sharing")=="true")"Đang chia sẻ theo chính sách của ba mẹ" else if(!policy().optBoolean("sharingEnabled",true))"Ba mẹ đang tạm dừng chia sẻ dữ liệu. Quản lý vẫn hoạt động." else "Cần hoàn tất quyền thông báo Android để chia sẻ."},13f,green)
   text(this,"Nếu Android dừng ứng dụng hoặc máy mất mạng, ba mẹ sẽ thấy thời điểm đồng bộ cuối cùng. Mở app sẽ kết nối lại kênh quản lý.",13f,muted)
  }
  card("Quyền trên điện thoại"){
   ui.pill(this,"Trạng thái được kiểm tra trực tiếp từ Android")
   permissionStep(this,"Thông báo quản lý",if(permission.notifications)"Đã cho phép thông báo trạng thái quản lý." else "Chưa cấp · cần để hiển thị hoạt động chia sẻ.",permission.notifications,"Đã cấp quyền thông báo","Cho phép thông báo"){requestAndroidPermission(33,arrayOf(Manifest.permission.POST_NOTIFICATIONS))}
   permissionStep(this,"Thời gian sử dụng",if(permission.usage)"Đã cấp Usage Access · có thể tính thời gian và hạn mức." else "Chưa cấp · mở Cài đặt và bật quyền cho Family Care · Con.",permission.usage,"Đã cấp quyền thời gian sử dụng","Thiết lập quyền thời gian sử dụng"){open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:$packageName")))}
   permissionStep(this,"Vị trí Android",if(permission.fine)"Đã cấp · vị trí chính xác" else if(permission.coarse)"Đã cấp · chỉ vị trí gần đúng" else "Chưa cấp · chưa thể lấy tọa độ.",permission.location,if(permission.fine)"Đã cấp vị trí chính xác" else "Đã cấp vị trí gần đúng","Cấp quyền vị trí"){requestAndroidPermission(31,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))}
   if(permission.coarse&&!permission.fine)button(this,"Nâng lên vị trí chính xác"){requestAndroidPermission(31,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))}
   permissionStep(this,"Vị trí/GPS hệ thống",if(permission.locationOn)"Đang bật · vẫn cần Android trả về tọa độ mới." else "Đang tắt · cấp quyền chưa đồng nghĩa với bật GPS.",permission.locationOn,"GPS đã bật","Bật Vị trí/GPS"){open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
   permissionStep(this,"Nhật ký cuộc gọi",if(permission.calls)"Đã cấp · chỉ chia sẻ metadata theo chính sách ba mẹ." else "Chưa cấp · một số thiết bị có thể không cho phép quyền này.",permission.calls,"Đã cấp quyền nhật ký gọi","Cho phép nhật ký gọi"){AlertDialog.Builder(this@MainActivity).setTitle("Chia sẻ nhật ký gọi?").setMessage("Chỉ gửi số, chiều, thời gian và thời lượng theo chính sách của ba mẹ. Không ghi âm.").setNegativeButton("Quay lại",null).setPositiveButton("Cấp quyền"){_,_->requestAndroidPermission(32,arrayOf(Manifest.permission.READ_CALL_LOG))}.show()}
  }
  locationCard()
  card("Quản lý thiết bị"){
   val enforcer=PolicyEnforcer(this@MainActivity,store);val protection=RemovalProtection(this@MainActivity,store)
   text(this,if(enforcer.supported())"Thiết bị/profile đã được quản lý: có thể thực thi hạn mức và lịch trong phạm vi Android cho phép." else "Máy cài thông thường chưa có quyền chặn app. Chỉ người quản trị mới thiết lập Device Owner/Profile Owner; app không tự thiết lập hoặc reset máy.",14f,muted)
   permissionStep(this,"Quyền khóa màn hình",if(permission.admin)"Đã cấp quyền Device Admin" else "Chưa cấp · ba mẹ chưa thể gửi lệnh khóa.",permission.admin,"Đã cấp quyền khóa màn hình","Cho phép ba mẹ gửi lệnh khóa"){open(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,ComponentName(this@MainActivity,CareAdminReceiver::class.java)).putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,"Cho phép ba mẹ gửi lệnh khóa màn hình; không thay đổi mã mở khóa."))}
   text(this,"Bảo vệ chống gỡ: ${mapOf("enabled" to "Đã bật", "disabled" to "Chưa bật", "unsupported" to "Cần quyền quản lý thiết bị", "unknown" to "Chưa xác nhận")[protection.state()]}",14f)
   if(!store.get("releaseRecovery").isNullOrEmpty())text(this,"Có phê duyệt gỡ cũ đã hết hạn hoặc chưa xác nhận. Nhờ ba mẹ kiểm tra trạng thái quản lý trước khi duyệt lại.",14f)
   text(this,"Bảo vệ chống gỡ cần ba mẹ hoặc quản trị viên thiết lập trên máy được quản trị.",13f,muted)
   val reason=input(this,"removalReason","Lý do muốn gỡ ứng dụng")
   button(this,"Xin ba mẹ cho phép gỡ"){val value=reason.text.toString();async{ChildActions(applicationContext).removalRequest(value)}}
   text(this,"Ba mẹ duyệt trong Thiết bị của con. Khi đồng bộ nhận phê duyệt, app xin Android giải phóng quản lý của chính app; một số profile cần quản trị viên xử lý.",13f,muted)
   history(this,"removalHistory")
   button(this,"Cập nhật phản hồi / xác nhận gỡ"){async{val result=SyncEngine(applicationContext).sync();if(paired())ChildActions(applicationContext).refreshHistory();result}}
  }
  card("Kết nối và dữ liệu"){
   text(this,"Máy chủ: ${store.get("server") ?: "Chưa ghép"}",13f,muted)
   liveText(this,{Telemetry(this@MainActivity,store).coverage()},13f)
   text(this,"Việc thu hồi kết nối do ba mẹ thực hiện trong app quản lý. Con có thể gửi yêu cầu xin gỡ ở trên.",13f,muted)
  }
 }
 private fun refreshManagedSession(){
  if(!resumed||!paired())return
  try{
   if(SyncService.running)startService(Intent(this,SyncService::class.java).setAction(SyncService.REFRESH_PERMISSIONS))
   else startForegroundService(Intent(this,SyncService::class.java))
  }catch(e:Exception){notice="Chưa kết nối lại được dịch vụ quản lý. ${e.message ?: "Mở lại ứng dụng."}"}
 }
 private fun permissionStep(parent:LinearLayout,title:String,detail:String,granted:Boolean,completed:String,request:String,action:()->Unit){
  ui.item(parent,if(granted)"check" else "lock",title,detail,if(granted)green else muted)
  button(parent,if(granted)completed else request,!granted,!granted,action=action).apply{
   if(granted){background=ui.shape(CareUi.LINE,12);setTextColor(muted);alpha=1f;contentDescription="$title · Đã cấp"}
  }
  ui.space(parent,8)
 }
 private fun requestAndroidPermission(code:Int,permissions:Array<String>){
  val missing=permissions.filter{checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
  if(missing.isEmpty()){render();return}
  val key="askedPermission:$code"
  if(store.get(key)=="true"&&missing.none{shouldShowRequestPermissionRationale(it)}){
   show("Android không hiện hộp thoại nữa. Mở Quyền trong Cài đặt ứng dụng để cho phép.")
   open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
  }else{store.put(key,"true");requestPermissions(permissions,code)}
 }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  refreshManagedSession()
  notice="Đã cập nhật quyền Android. Chế độ chia sẻ vẫn theo chính sách của ba mẹ."
  render()
 }
}
