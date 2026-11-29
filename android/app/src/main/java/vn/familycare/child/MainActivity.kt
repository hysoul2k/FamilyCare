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

class MainActivity:Activity() {
 private lateinit var store:SecureStore
 private lateinit var content:LinearLayout
 private val handler=Handler(Looper.getMainLooper())
 private val drafts=mutableMapOf<String,String>()
 private val buttons=mutableListOf<Button>()
 private val live=mutableListOf<()->Unit>()
 private var tab=0
 private var busy=false
 private var operationVersion=0L
 private var notificationGeneration=0L
 private var presentation=""
 private var notice=""
 private var message:TextView?=null
 private val green=Color.rgb(51,103,77)
 private val ink=Color.rgb(32,48,42)
 private val muted=Color.rgb(94,111,102)
 private val pulse=object:Runnable{override fun run(){if(busy!=ChildWork.busy||operationVersion!=ChildWork.version){busy=ChildWork.busy;operationVersion=ChildWork.version;notice=ChildWork.result;render()}else if(presentation!=uiState())render() else live.forEach{it()};handler.postDelayed(this,750)}}
 private fun uiState()="${paired()}:${store.get("sharing")}:${SyncService.running}"
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
 private fun paired()=store.token()!=null
 private fun policy()=JSONObject(store.get("policy") ?: "{}")
 private fun date(value:Long)=if(value<=0)"Chưa có" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,java.util.Locale.forLanguageTag("vi-VN")).format(Date(value))
 private fun shape(color:Int,radius:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);store=SecureStore(this)
  tab=savedInstanceState?.getInt("tab") ?: 0
  savedInstanceState?.getBundle("drafts")?.let{b->b.keySet().forEach{k->drafts[k]=b.getString(k) ?: ""}}
  window.statusBarColor=Color.rgb(245,248,243);window.navigationBarColor=Color.rgb(245,248,243)
  window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
 }
 override fun onResume(){super.onResume();busy=ChildWork.busy;if(operationVersion!=ChildWork.version){operationVersion=ChildWork.version;notice=ChildWork.result};if(!busy&&!SyncService.running&&store.get("sharing")=="true"){store.put("sharing","false");notice="Dịch vụ đã dừng. Con có thể bật lại chia sẻ khi sẵn sàng."};render();handler.removeCallbacks(pulse);handler.post(pulse)}
 override fun onPause(){handler.removeCallbacks(pulse);super.onPause()}
 override fun onSaveInstanceState(outState:Bundle){outState.putInt("tab",tab);outState.putBundle("drafts",Bundle().apply{drafts.forEach{(k,v)->putString(k,v)}});super.onSaveInstanceState(outState)}
 override fun onDestroy(){handler.removeCallbacks(pulse);super.onDestroy()}
 private fun text(parent:LinearLayout,value:String,size:Float=15f,color:Int=ink,bold:Boolean=false):TextView=TextView(this).apply{text=value;textSize=size;setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(5),0,dp(5));parent.addView(this)}
 private fun liveText(parent:LinearLayout,value:()->String,size:Float=15f,color:Int=muted){val view=text(parent,value(),size,color);live.add{view.text=value()}}
 private fun card(title:String,body:LinearLayout.()->Unit){
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(14),dp(18),dp(16));background=shape(Color.WHITE);elevation=dp(1).toFloat()}
  content.addView(box,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(14)})
  text(box,title,19f,ink,true);box.body()
 }
 private fun button(parent:LinearLayout,label:String,primary:Boolean=false,enabled:Boolean=true,always:Boolean=false,action:()->Unit):Button=Button(this).apply{
  text=label;isAllCaps=false;textSize=14f;minHeight=dp(48);setPadding(dp(12),dp(8),dp(12),dp(8));setTextColor(if(primary)Color.WHITE else green);background=shape(if(primary)green else Color.rgb(234,242,234),12)
  isEnabled=enabled&&(!busy||always);alpha=if(isEnabled)1f else .45f
  parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(9)})
  if(enabled&&!always)buttons.add(this)
  setOnClickListener{try{action()}catch(e:Exception){show(e.message ?: "Không thực hiện được thao tác.")}}
 }
 private fun input(parent:LinearLayout,key:String,label:String,type:Int=InputType.TYPE_CLASS_TEXT,initial:String=""):EditText {
  text(parent,label,13f,muted,true)
  return EditText(this).apply{
   hint=label;textSize=16f;setTextColor(ink);inputType=type;isSingleLine=true;setPadding(dp(8),dp(8),dp(8),dp(8));setText(drafts[key] ?: initial)
   filters=arrayOf(InputFilter.LengthFilter(if(key=="server")500 else if(key=="code")200 else 500))
   addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){drafts[key]=s.toString()};override fun afterTextChanged(s:Editable?){}})
   parent.addView(this,LinearLayout.LayoutParams(-1,dp(52)))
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
  presentation=uiState()
  live.clear();buttons.clear()
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(14),dp(18),0);setBackgroundColor(Color.rgb(245,248,243))}
  root.setOnApplyWindowInsetsListener{view,insets->view.setPadding(dp(18),dp(14)+insets.systemWindowInsetTop,dp(18),insets.systemWindowInsetBottom);insets}
  val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  text(header,"familycare · con",14f,green,true);text(header,if(paired())listOf("Ngày mới cùng con","Quy tắc của gia đình","Ba mẹ luôn ở đây","Thiết bị của con")[tab] else "Kết nối với gia đình",25f,ink,true)
  root.addView(header)
  message=text(root,if(busy)"Đang xử lý…" else if(notice.isNotEmpty())notice else store.get("status") ?: "Cùng ba mẹ thiết lập để bắt đầu.",13f,green)
  if(busy&&paired())button(root,"Dừng chia sẻ / hủy yêu cầu bật",always=true){stopSharing();render()}
  val scroll=ScrollView(this).apply{isFillViewport=true}
  content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dp(10),0,dp(12))};scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(!paired())pairing() else {
   when(tab){0->home();1->rules();2->help();else->settings()}
   val nav=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,dp(8),0,dp(12))}
   listOf("Trang chủ","Quy tắc","Trợ giúp","Cài đặt").forEachIndexed{i,label->
    nav.addView(Button(this).apply{text=label;isAllCaps=false;textSize=12f;setTextColor(if(tab==i)Color.WHITE else green);background=shape(if(tab==i)green else Color.TRANSPARENT,12);setOnClickListener{tab=i;notice="";render()}},LinearLayout.LayoutParams(0,dp(52),1f))
   };root.addView(nav)
  }
  setContentView(root)
 }
 private fun pairing(){
  card("Chào con!"){
   text(this,"App này kết nối điện thoại của con với gia đình. Con biết dữ liệu nào đang được chia sẻ và có thể dừng chia sẻ. Vị trí và nhật ký cuộc gọi là quyền riêng, không bắt buộc.",15f,muted)
   if(!store.get("status").isNullOrEmpty())text(this,store.get("status")!!,14f,green)
   if(store.get("recoveryRequired")=="true")text(this,"Thiết bị còn trạng thái quản lý cần ba mẹ hoặc quản trị viên kiểm tra trước khi ghép lại.",14f)
   if(store.get("recoveryRequired")=="true")button(this,"Kiểm tra sau khi đã phục hồi quản lý"){async{synchronized(SyncEngine.guard){DeviceSession.verifyRecovery(applicationContext)}}}
  }
  card("Ghép điện thoại"){
   val server=input(this,"server","Địa chỉ máy chủ",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,store.get("server") ?: "")
   text(this,"Android Emulator trên cùng máy: http://10.0.2.2:5173. Điện thoại thật dùng địa chỉ máy chủ mà ba mẹ cung cấp.",12f,muted)
   val name=input(this,"deviceName","Tên điện thoại",initial=Build.MODEL)
   val code=input(this,"code","Mã ghép do ba mẹ tạo",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS)
   text(this,"Ba mẹ mở Thiết bị của con → tạo mã ghép. Mã dùng một lần, có hạn 10 phút.",13f,muted)
   button(this,"Kết nối với gia đình",true){val url=server.text.toString();val pairing=code.text.toString().trim();val deviceName=name.text.toString().trim();async{
    synchronized(SyncEngine.guard){check(store.token()==null){"Thiết bị đã được ghép."};check(store.get("recoveryRequired")!="true"){"Nhờ ba mẹ xử lý trạng thái quản lý cũ trước khi ghép lại."};check(deviceName.length in 1..100&&pairing.isNotEmpty()){ "Nhập tên điện thoại và mã ghép." }
    val canonical=ChildRules.serverUrl(url,BuildConfig.DEBUG)
    val result=JSONObject(DeviceApi(canonical).request("device/enroll",JSONObject().put("code",pairing).put("name",deviceName).put("platform","Android")))
    store.clear();store.put("server",canonical);store.put("deviceId",result.getString("deviceId"));store.put("deviceName",deviceName);store.put("policy",result.getJSONObject("policy").toString());store.put("sharing","false");store.saveToken(result.getString("token"));drafts.remove("code");tab=3
    "Đã kết nối! Con chọn các quyền cần dùng rồi bật chia sẻ."
   }} }
  }
 }
 private fun home(){
  card("Kết nối gia đình"){
   liveText(this,{if(SyncService.running&&store.get("sharing")=="true")"● Đang bật chia sẻ" else "○ Đang dừng chia sẻ"},18f,green)
   text(this,store.get("deviceName") ?: Build.MODEL,14f)
   liveText(this,{"Đồng bộ thành công gần nhất: ${date(store.get("lastSync")?.toLongOrNull() ?: 0)}"})
   liveText(this,{store.get("status") ?: "Chưa đồng bộ."},13f)
   button(this,"Đồng bộ ngay",true){async{SyncEngine(applicationContext).sync()}}
   if(store.get("sharing")=="true")button(this,"Dừng chia sẻ",always=true){stopSharing();render()} else button(this,"Bật chia sẻ"){requestSharing()}
  }
  card("Thời gian hôm nay"){
   liveText(this,{
    val totals=Telemetry(this@MainActivity,store).totals(policy());val total=totals.keys().asSequence().sumOf{totals.optDouble(it,0.0)}
    if(Telemetry(this@MainActivity,store).usageAllowed())"${"%.1f".format(total)} phút đã quan sát" else "Chưa cấp quyền xem thời gian sử dụng"
   },24f,green)
   text(this,"Chỉ thống kê từ lúc con bật chia sẻ và cấp quyền. Khoảng thiếu dữ liệu không có nghĩa là không sử dụng.",13f,muted)
   liveText(this,{"Dữ liệu chờ gửi: ${Telemetry(this@MainActivity,store).pendingCount()} sự kiện"})
  }
  card("Vị trí gần nhất"){
   liveText(this,{
    val location=JSONObject(store.get("lastLocation") ?: "{}")
    if(!location.has("lat"))"Chưa có vị trí từ điện thoại." else "${location.optDouble("lat")}, ${location.optDouble("lng")}\n${date(location.optLong("capturedAt"))} · Sai số ${location.optDouble("accuracy").toInt()} m${if(location.optBoolean("mock"))"\nVị trí mô phỏng từ emulator/thiết bị thử nghiệm" else ""}"
   })
   liveText(this,{store.get("locationStatus") ?: "Cấp quyền vị trí và bật chia sẻ để gửi."},13f)
   button(this,"Lấy và gửi vị trí hiện tại",enabled=store.get("sharing")=="true"){async{ChildActions(applicationContext).shareLocation()}}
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
  card("Chia sẻ do con chủ động"){
   text(this,"Khi bật: gửi thời gian sử dụng và danh sách app nếu có quyền; vị trí và nhật ký cuộc gọi chỉ khi cấp riêng. Không đọc tin nhắn hay ghi âm. Khi dừng: không thu hoặc gửi telemetry; quy tắc đã áp dụng vẫn còn.",14f,muted)
   if(store.get("sharing")=="true")button(this,"Dừng chia sẻ",always=true){stopSharing();render()} else button(this,"Bật chia sẻ và đồng bộ nền",true){requestSharing()}
   text(this,"Android có thể dừng dịch vụ khi tiết kiệm pin hoặc khởi động lại. App không tự bật chia sẻ lại.",13f,muted)
  }
  card("Quyền trên điện thoại"){
   text(this,"Thời gian sử dụng: ${if(telemetry.usageAllowed())"Đã cấp" else "Chưa cấp"}",14f)
   button(this,"Thiết lập quyền thời gian sử dụng"){open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}
   val fine=telemetry.permission(Manifest.permission.ACCESS_FINE_LOCATION);val coarse=telemetry.permission(Manifest.permission.ACCESS_COARSE_LOCATION)
   text(this,"Vị trí: ${if(fine)"Chính xác" else if(coarse)"Gần đúng" else "Chưa cấp"}",14f)
   button(this,"Cấp quyền vị trí"){requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),31)}
   button(this,"Mở cài đặt GPS"){open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
   text(this,"Nhật ký cuộc gọi: ${if(telemetry.permission(Manifest.permission.READ_CALL_LOG))"Đã cấp" else "Chưa cấp"}",14f)
   button(this,"Cho phép chia sẻ nhật ký gọi"){AlertDialog.Builder(this@MainActivity).setTitle("Chia sẻ nhật ký gọi?").setMessage("Chỉ gửi số, chiều, thời gian và thời lượng khi con bật chia sẻ. Không ghi âm. Một số thiết bị không cho quyền này.").setNegativeButton("Hủy",null).setPositiveButton("Cấp quyền"){_,_->requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG),32)}.show()}
   button(this,"Mở quyền ứng dụng / thu hồi quyền"){open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
  }
  card("Quản lý thiết bị"){
   val enforcer=PolicyEnforcer(this@MainActivity,store);val protection=RemovalProtection(this@MainActivity,store)
   text(this,if(enforcer.supported())"Thiết bị/profile đã được quản lý: có thể thực thi hạn mức và lịch trong phạm vi Android cho phép." else "Máy cài thông thường chưa có quyền chặn app. Chỉ người quản trị mới thiết lập Device Owner/Profile Owner; app không tự thiết lập hoặc reset máy.",14f,muted)
   val manager=getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
   text(this,"Quyền khóa màn hình: ${if(manager.isAdminActive(ComponentName(this@MainActivity,CareAdminReceiver::class.java)))"Đã cấp" else "Chưa cấp"}",14f)
   button(this,"Cho phép ba mẹ gửi lệnh khóa"){open(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,ComponentName(this@MainActivity,CareAdminReceiver::class.java)).putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,"Cho phép ba mẹ gửi lệnh khóa màn hình; không thay đổi mã mở khóa."))}
   text(this,"Bảo vệ chống gỡ: ${mapOf("enabled" to "Đã bật", "disabled" to "Chưa bật", "unsupported" to "Cần quyền quản lý thiết bị", "unknown" to "Chưa xác nhận")[protection.state()]}",14f)
   if(!store.get("releaseRecovery").isNullOrEmpty())text(this,"Có phê duyệt gỡ cũ đã hết hạn hoặc chưa xác nhận. Nhờ ba mẹ kiểm tra trạng thái quản lý trước khi duyệt lại.",14f)
   button(this,"Bật bảo vệ chống gỡ",enabled=protection.supported()){AlertDialog.Builder(this@MainActivity).setTitle("Bật bảo vệ chống gỡ?").setMessage("Sau khi bật, cần ba mẹ phê duyệt yêu cầu gỡ. Chia sẻ dữ liệu vẫn có thể dừng riêng.").setNegativeButton("Hủy",null).setPositiveButton("Bật"){_,_->async{synchronized(SyncEngine.guard){RemovalProtection(applicationContext,store).enable();SyncEngine(applicationContext).sync();"Android đã xác nhận bật bảo vệ chống gỡ."}}}.show()}
   val reason=input(this,"removalReason","Lý do muốn gỡ ứng dụng")
   button(this,"Xin ba mẹ cho phép gỡ"){val value=reason.text.toString();async{ChildActions(applicationContext).removalRequest(value)}}
   text(this,"Ba mẹ duyệt trong Thiết bị của con. Khi đồng bộ nhận phê duyệt, app xin Android giải phóng quản lý của chính app; một số profile cần quản trị viên xử lý.",13f,muted)
   history(this,"removalHistory")
   button(this,"Cập nhật phản hồi / xác nhận gỡ"){async{val result=SyncEngine(applicationContext).sync();if(paired())ChildActions(applicationContext).refreshHistory();result}}
  }
  card("Kết nối và dữ liệu"){
   text(this,"Máy chủ: ${store.get("server") ?: "Chưa ghép"}",13f,muted)
   liveText(this,{Telemetry(this@MainActivity,store).coverage()},13f)
   button(this,"Gỡ ghép và xóa dữ liệu trên máy"){AlertDialog.Builder(this@MainActivity).setTitle("Gỡ kết nối với gia đình?").setMessage("Dừng chia sẻ, bỏ hạn chế do app đã đặt và xóa dữ liệu trên máy. Dữ liệu đã gửi được ba mẹ quản lý trên web. Khi đã bật bảo vệ chống gỡ, cần dùng yêu cầu phê duyệt ở trên.").setNegativeButton("Giữ kết nối",null).setPositiveButton("Gỡ ghép"){_,_->async{unpair()}}.show()}
  }
 }
 private fun requestSharing(){
  if(SyncService.running){show("Chia sẻ đang chạy. Dừng trước khi bật lại để cập nhật quyền.");return}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){notificationGeneration=ChildWork.sharingGeneration.get();requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),33);return}
  startSharing()
 }
 private fun startSharing(){
  check(paired()){ "Hãy ghép thiết bị trước." };check(store.get("pendingRelease").isNullOrEmpty()){ "Đang chờ xác nhận giải phóng quản lý. Bấm cập nhật phản hồi gỡ." }
  val generation=ChildWork.sharingGeneration.get()
  async{synchronized(SyncEngine.guard){
   check(ChildWork.sharingGeneration.get()==generation){"Đã hủy bật chia sẻ."}
   Telemetry(applicationContext,store).resetCollection()
   check(ChildWork.sharingGeneration.get()==generation){"Đã hủy bật chia sẻ."}
   runOnUiThread{
    if(!isDestroyed&&!isFinishing&&hasWindowFocus()&&ChildWork.sharingGeneration.get()==generation){
     try{store.put("sharing","true");startForegroundService(Intent(this,SyncService::class.java))}catch(e:Exception){store.put("sharing","false");show(e.message ?: "Chưa bật được chia sẻ.")}
    }
   }
   "Đã chuẩn bị chia sẻ. Nếu chưa thấy thông báo thường trực, hãy bấm bật lại khi app đang mở."
  }}
 }
 private fun stopSharing(){ChildWork.sharingGeneration.incrementAndGet();store.put("sharing","false");stopService(Intent(this,SyncService::class.java));notice="Đã dừng chia sẻ. Quy tắc đã áp dụng vẫn có hiệu lực. Bấm Đồng bộ ngay để cập nhật trạng thái với ba mẹ."}
 private fun unpair():String=synchronized(SyncEngine.guard){
  check(!RemovalProtection(this,store).supported()&&store.get("pendingRelease").isNullOrEmpty()){ "Thiết bị đang được quản lý. Bật bảo vệ chống gỡ và xin ba mẹ duyệt gỡ, hoặc nhờ quản trị viên giải phóng trước khi xóa kết nối." }
  store.put("sharing","false");stopService(Intent(this,SyncService::class.java))
  PolicyEnforcer(this,store).clear()
  val confirmed=try{DeviceApi(store.get("server") ?: error("Chưa ghép"),store.token()).request("device/unpair",JSONObject());true}catch(_:DeviceRevokedException){true}catch(_:java.io.IOException){false}
  store.clear();drafts.clear();tab=0
  "Đã gỡ ghép và xóa dữ liệu trên máy. "+if(confirmed)"Máy chủ đã thu hồi kết nối." else "Chưa xác nhận máy chủ thu hồi; nhờ ba mẹ thu hồi trên web."
 }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==33){if(grantResults.isNotEmpty()&&grantResults[0]==PackageManager.PERMISSION_GRANTED&&ChildWork.sharingGeneration.get()==notificationGeneration)try{startSharing()}catch(e:Exception){show(e.message ?: "Chưa bật được chia sẻ.")}else show("Chưa bật chia sẻ. Cho phép thông báo rồi bấm bật chia sẻ khi sẵn sàng.")}
  else{if(SyncService.running)stopSharing();notice="Quyền đã được cập nhật. Con có thể bật lại chia sẻ; nếu Android không hỏi nữa, mở quyền ứng dụng trong Cài đặt.";render()}
 }
}
