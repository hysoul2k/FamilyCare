package vn.familycare.parent

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import vn.familycare.ui.CareUi

/** Dialogs capture a resource, while authorization is rechecked when saving. */
internal fun MainActivity.form(title:String,build:LinearLayout.(AlertDialog)->Unit){
 if(busy)return
 val content=ui.column(20);val scroll=ScrollView(this).apply{addView(content)}
 val dialog=AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Đóng",null).create()
 content.build(dialog);dialog.show()
}
internal fun MainActivity.childForm(record:JSONObject?=null){
 if(record==null&&!owner())return
 if(record!=null&&!can("child.write",record.optString("id")))return
 form(if(record==null)"Hồ sơ thành viên nhỏ" else "Chỉnh sửa hồ sơ") { dialog->
  val d=record?.data()?:JSONObject();val name=ui.field(this,"Tên của con",d.optString("name"))
  val age=ui.field(this,"Tuổi (0–17)",if(d.has("age"))d.optInt("age").toString() else "",InputType.TYPE_CLASS_NUMBER)
  val school=ui.field(this,"Trường học (tùy chọn)",d.optString("school"));val klass=ui.field(this,"Lớp (tùy chọn)",d.optString("className"))
  ui.button(this,"Lưu hồ sơ"){
   val n=name.text.toString().trim();val a=age.text.toString().toIntOrNull()
   if(n.isEmpty()){name.error="Nhập tên của con";return@button};if(a==null||a !in 0..17){age.error="Tuổi từ 0 đến 17";return@button}
   if(record==null&&!owner()){toast("Chỉ chủ gia đình được thêm trẻ.");return@button}
   val body=JSONObject().put("name",n).put("age",a).put("school",school.text.toString().trim()).put("className",klass.text.toString().trim())
   dialog.dismiss();mutate(if(record==null)"children" else "children/${record.optString("id")}",body,if(record==null)"POST" else "PUT",if(record==null)null else "child.write",record?.optString("id")?:childId,"Đã lưu hồ sơ của con.")
  }
 }
}
internal fun MainActivity.pairForm(){
 if(!can("device.enroll")||busy)return
 val id=childId;val endpoint=path("pairing")
 launch{api.request(endpoint,JSONObject().put("childId",id))}.then{result->render()
  form("Kết nối điện thoại của con"){dialog->
   ui.pill(this,"MÃ DÙNG MỘT LẦN · 10 PHÚT")
   ui.text(this,currentChild()?.data()?.optString("name")?:"Điện thoại của con",18f,CareUi.INK,true)
   val code=result.optString("code");ui.text(this,code,32f,CareUi.TEAL,true).apply{setTextIsSelectable(true);letterSpacing=.12f}
   ui.text(this,"Mở Family Care · Con, nhập mã này rồi làm theo hướng dẫn cấp quyền. Không chia sẻ mã với người lạ.",14f,CareUi.MUTED)
   ui.text(this,"Hết hạn: ${whenText(result.optLong("expiresAt"))}",12f,CareUi.MUTED)
   ui.button(this,"Sao chép mã ghép"){(getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Mã ghép Family Care",code));toast("Đã sao chép mã ghép.")}
   ui.button(this,"Đã ghép xong · kiểm tra",false){dialog.dismiss();refresh()}
  }
 }
}
internal fun MainActivity.savePolicy(record:JSONObject,policy:JSONObject){
 mutate("devices/${record.optString("id")}/policy",JSONObject().put("expectedVersion",record.data().optJSONObject("policy")?.optInt("version")).put("policy",policy),"PUT","policy.write",record.data().optString("childId"),"Đã lưu quy tắc. Chờ thiết bị xác nhận thực thi.")
}
internal fun MainActivity.policyForm(record:JSONObject){
 if(!can("policy.write",record.data().optString("childId")))return
 val p=record.data().optJSONObject("policy")?:return
 form("Hạn mức mỗi ngày"){dialog->
  ui.text(this,"Thiết lập cho ${record.data().optString("name")}. Giới hạn chỉ được thực thi khi Android có quyền quản lý thiết bị.",13f,CareUi.MUTED)
  val minutes=ui.field(this,"Số phút mỗi ngày (0–1440)",p.optInt("dailyLimitMinutes").toString(),InputType.TYPE_CLASS_NUMBER)
  ui.text(this,"Múi giờ: ${p.optString("timezone")}. Phút thưởng được quản lý qua yêu cầu xin giờ của con.",12f,CareUi.MUTED)
  ui.button(this,"Lưu hạn mức") {val n=minutes.text.toString().toIntOrNull();if(n==null||n !in 0..1440){minutes.error="Nhập từ 0 đến 1440 phút";return@button};val copy=JSONObject(p.toString()).put("dailyLimitMinutes",n);dialog.dismiss();savePolicy(record,copy)}
 }
}
internal fun MainActivity.scheduleForm(record:JSONObject){
 if(!can("policy.write",record.data().optString("childId")))return
 val p=record.data().optJSONObject("policy")?:return
 form("Lịch học & giờ ngủ"){dialog->
  val schedules=p.optJSONArray("schedules")?:JSONArray()
  schedules.objects().forEachIndexed{i,s->ui.item(this,"clock",s.optString("name","Lịch tập trung"),"${s.optString("start")}–${s.optString("end")}")
   ui.button(this,"Xóa lịch này",false){confirm("Xóa lịch?","Quy tắc khác của thiết bị được giữ nguyên."){val next=JSONArray();schedules.objects().filterIndexed{index,_->index!=i}.forEach{next.put(it)};dialog.dismiss();savePolicy(record,JSONObject(p.toString()).put("schedules",next))}}
  }
  ui.divider(this);ui.text(this,"Thêm lịch tập trung",16f,CareUi.INK,true)
  val name=ui.field(this,"Tên lịch","Giờ học");val start=ui.field(this,"Bắt đầu (HH:mm)","19:00");val end=ui.field(this,"Kết thúc (HH:mm)","21:00")
  ui.text(this,"Ngày áp dụng",12f,CareUi.MUTED,true)
  val days=(0..6).map{day->CheckBox(this@scheduleForm).apply{text=dayLabel(day);isChecked=day in 1..5;minHeight=ui.dp(48)}.also{addView(it)}}
  val allowed=ui.field(this,"App được dùng (package, cách nhau dấu phẩy)")
  ui.text(this,"Lịch có thể qua nửa đêm. App thiết yếu vẫn được bảo vệ. Để trống app được dùng nghĩa là chỉ app thiết yếu được dùng trong lịch.",12f,CareUi.MUTED)
  ui.button(this,"Thêm và lưu lịch"){
   val regex=Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
   val a=start.text.toString().trim();val b=end.text.toString().trim();if(!regex.matches(a)){start.error="Ví dụ 19:00";return@button};if(!regex.matches(b)){end.error="Ví dụ 21:00";return@button}
   val selected=days.mapIndexedNotNull{i,c->if(c.isChecked)i else null};if(selected.isEmpty()){toast("Chọn ít nhất một ngày.");return@button}
   if(schedules.length()>=20){toast("Tối đa 20 lịch cho một thiết bị.");return@button}
   val packages=allowed.text.toString().split(',').map{it.trim()}.filter{it.isNotEmpty()};if(packages.any{!Regex("^[A-Za-z0-9_.-]{1,200}$").matches(it)}){allowed.error="Package ứng dụng không hợp lệ";return@button}
   val next=JSONArray(schedules.toString()).put(JSONObject().put("name",name.text.toString().trim()).put("start",a).put("end",b).put("days",JSONArray(selected)).put("allowedPackages",JSONArray(packages)))
   dialog.dismiss();savePolicy(record,JSONObject(p.toString()).put("schedules",next))
  }
 }
}
internal fun MainActivity.appPolicyForm(record:JSONObject){
 if(!can("policy.write",record.data().optString("childId")))return
 val p=record.data().optJSONObject("policy")?:return
 form("Quản lý từng ứng dụng"){dialog->
  ui.text(this,"Chọn ứng dụng để đặt hạn mức. Việc thực thi cần quyền Device Owner/Profile Owner và xác nhận từ Android.",13f,CareUi.MUTED)
  val installed=record.data().optJSONArray("installedApps").objects()
  val protected=record.data().optJSONArray("protectedPackages").strings().toSet()+p.optJSONArray("essentialPackages").strings()
  val block=p.optJSONArray("blockedPackages").strings().toSet()
  if(installed.isEmpty())ui.text(this,"Chưa nhận danh sách ứng dụng. Con cần bật chia sẻ và cấp Usage Access.",13f,CareUi.MUTED)
  installed.sortedBy{it.optString("name")}.take(200).forEach{app->val pkg=app.optString("packageId");ui.item(this,"grid",app.optString("name",pkg),if(pkg in protected)"Ứng dụng được bảo vệ" else "${if(pkg in block)"Đang bị hạn chế" else "Đang cho phép"} · ${p.optJSONObject("appLimits")?.optInt(pkg,-1)?.let{if(it>=0)"$it phút/ngày" else "Chưa đặt hạn mức"}}",action=if(pkg in protected)null else {{dialog.dismiss();appLimitForm(record,pkg,app.optString("name",pkg))}})}
 }
}
private fun MainActivity.appLimitForm(record:JSONObject,pkg:String,name:String){
 val p=record.data().optJSONObject("policy")?:return
 form(name){dialog->
  val blocked=CheckBox(this@appLimitForm).apply{text="Hạn chế ứng dụng này";isChecked=p.optJSONArray("blockedPackages").strings().contains(pkg);minHeight=ui.dp(48)};addView(blocked)
  val old=p.optJSONObject("appLimits")?.optInt(pkg,-1)?:-1
  val limit=ui.field(this,"Phút/ngày (để trống nếu không giới hạn)",if(old>=0)old.toString()else "",InputType.TYPE_CLASS_NUMBER)
  ui.button(this,"Lưu quy tắc ứng dụng"){
   val raw=limit.text.toString();val n=raw.toIntOrNull();if(raw.isNotBlank()&&(n==null||n !in 0..1440)){limit.error="Nhập từ 0 đến 1440 phút";return@button}
   val copy=JSONObject(p.toString());val set=p.optJSONArray("blockedPackages").strings().toMutableSet();if(blocked.isChecked)set.add(pkg)else set.remove(pkg)
   val limits=JSONObject((p.optJSONObject("appLimits")?:JSONObject()).toString());if(n!=null)limits.put(pkg,n)else limits.remove(pkg)
   copy.put("blockedPackages",JSONArray(set)).put("appLimits",limits);dialog.dismiss();savePolicy(record,copy)
  }
 }
}
internal fun MainActivity.decision(record:JSONObject,approved:Boolean){
 val removal=record.optString("kind")=="removal_request";val d=record.data();val child=d.optString("childId")
 if(if(removal)!owner()else !can("policy.approve",child))return
 confirm(if(approved)"Phê duyệt yêu cầu?" else "Từ chối yêu cầu?",if(removal&&approved)"Chờ thiết bị xác nhận giải phóng quản lý Android. Phê duyệt có hạn 10 phút." else if(approved)"Thêm ${d.optInt("minutes")} phút cho hôm nay. Thiết bị cần đồng bộ quy tắc mới." else "Con sẽ nhận phản hồi khi cập nhật ứng dụng."){
  mutate("${if(removal)"removal-requests" else "time-requests"}/${record.optString("id")}/decision",JSONObject().put("decision",if(approved)"approved" else "rejected"),permission=if(removal)null else "policy.approve",id=child)
 }
}
internal fun MainActivity.acceptInviteForm(){
 form("Nhận lời mời gia đình"){dialog->
  ui.text(this,"Đăng nhập bằng đúng email được mời. Sau khi nhận lời mời, chủ gia đình cần phê duyệt trước khi bạn thấy dữ liệu.",13f,CareUi.MUTED)
  val token=ui.field(this,"Mã mời hoặc liên kết lời mời")
  ui.button(this,"Gửi yêu cầu tham gia"){
   val raw=token.text.toString().trim();val value=if(raw.contains("invite="))android.net.Uri.parse(raw).getQueryParameter("invite")?:"" else raw
   if(value.length !in 32..200){token.error="Mã mời chưa hợp lệ";return@button}
   dialog.dismiss();launch{api.request("invitations/accept",JSONObject().put("token",value))}.then{notice="Đã nhận lời mời. Chờ chủ gia đình phê duyệt.";familyId="";childId="";deviceId="";refresh()}
  }
 }
}
internal fun MainActivity.caregiverForm(){
 if(!owner())return
 if(childId.isEmpty()){toast("Thêm hồ sơ trẻ trước khi mời người chăm sóc.");return}
 val selectedChild=childId
 form("Mời người đồng hành"){dialog->
  ui.text(this,"Cấp quyền cho ${currentChild()?.data()?.optString("name")}. Lời mời chỉ có hiệu lực sau khi bạn duyệt người nhận.",13f,CareUi.MUTED)
  val name=ui.field(this,"Tên người được mời");val email=ui.field(this,"Email người nhận",type=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
  val roles=listOf("Giáo viên","Bảo mẫu","Người chăm sóc","Phụ huynh")
  val spinner=Spinner(this@caregiverForm).apply{adapter=ArrayAdapter(this@caregiverForm,android.R.layout.simple_spinner_dropdown_item,roles);minimumHeight=ui.dp(48)};addView(spinner)
  val start=ui.field(this,"Bắt đầu lịch (HH:mm)","07:00");val end=ui.field(this,"Kết thúc lịch (HH:mm)","18:00")
  ui.text(this,"Ngày được truy cập",12f,CareUi.MUTED,true)
  val days=(0..6).map{d->CheckBox(this@caregiverForm).apply{text=dayLabel(d);isChecked=d in 1..5;minHeight=ui.dp(48)}.also{addView(it)}}
  val expires=ui.field(this,"Có hiệu lực trong (1–365 ngày)","30",InputType.TYPE_CLASS_NUMBER)
  ui.text(this,"Chọn từng quyền · mặc định chưa cấp",14f,CareUi.INK,true)
  val common=listOf("child.read","device.read","location.read","usage.read","alerts.read","alerts.resolve")
  val parental=listOf("child.write","device.enroll","device.revoke","policy.read","policy.write","policy.approve","command.lock","location.refresh")
  val choices=(common+parental).associateWith{permission->CheckBox(this@caregiverForm).apply{text=permissionLabel(permission);minHeight=ui.dp(48);isChecked=false}.also{addView(it)}}
  fun restrict(){parental.forEach{choices[it]?.apply{visibility=if(spinner.selectedItemPosition==3)android.view.View.VISIBLE else android.view.View.GONE;if(spinner.selectedItemPosition!=3)isChecked=false}}}
  spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(parent:AdapterView<*>?){};override fun onItemSelected(parent:AdapterView<*>?,view:android.view.View?,position:Int,id:Long){restrict()}};restrict()
  ui.button(this,"Kiểm tra và tạo lời mời"){
   if(!owner())return@button
   val n=name.text.toString().trim();val e=email.text.toString().trim();val count=expires.text.toString().toIntOrNull();val from=start.text.toString();val until=end.text.toString()
   if(n.isEmpty()){name.error="Nhập tên người nhận";return@button};if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){email.error="Email không hợp lệ";return@button}
   if(count==null||count !in 1..365){expires.error="Nhập 1–365 ngày";return@button}
   val regex=Regex("^([01]\\d|2[0-3]):[0-5]\\d$");if(!regex.matches(from)||!regex.matches(until)){start.error="Giờ theo dạng HH:mm";return@button}
   val permissions=choices.filter{it.value.isChecked&&(spinner.selectedItemPosition==3||it.key in common)}.keys.toList();val chosenDays=days.mapIndexedNotNull{i,c->if(c.isChecked)i else null}
   if(permissions.isEmpty()||chosenDays.isEmpty()){toast("Chọn ít nhất một quyền và một ngày.");return@button}
   val role=listOf("teacher","babysitter","caregiver","parent")[spinner.selectedItemPosition]
   val body=JSONObject().put("name",n).put("email",e).put("role",role).put("childId",selectedChild).put("permissions",JSONArray(permissions)).put("schedule",JSONObject().put("start",from).put("end",until).put("days",JSONArray(chosenDays))).put("expiresAt",System.currentTimeMillis()+count*86400000L)
   confirm("Xác nhận quyền chăm sóc", "$e\n${permissions.joinToString(", "){permissionLabel(it)}}\n${chosenDays.joinToString(", "){dayLabel(it)}} · $from–$until · $count ngày"){
    dialog.dismiss();val endpoint=path("caregivers");launch{api.request(endpoint,body)}.then{result->render();form("Lời mời đã được tạo"){inviteDialog->
     ui.text(this,"Gửi mã cho đúng người nhận. Bạn vẫn cần duyệt yêu cầu tham gia trong mục Gia đình.",13f,CareUi.MUTED)
     val code=result.optString("token");ui.button(this,"Sao chép mã mời"){(getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Mời chăm sóc Family Care",code));toast("Đã sao chép mã mời.")};ui.button(this,"Xong",false){inviteDialog.dismiss();refresh()}
    }}
   }
  }
 }
}
