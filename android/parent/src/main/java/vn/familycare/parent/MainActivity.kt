package vn.familycare.parent

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import vn.familycare.ui.CareUi
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity:Activity(){
 internal lateinit var ui:CareUi
 internal lateinit var api:ManagerApi
 internal lateinit var session:ManagerSession
 internal var snapshot:JSONObject?=null
 internal var childId=""
 internal var familyId=""
 internal var deviceId=""
 internal var tab=0
 internal var detail=""
 internal var busy=false
 internal var notice=""
 internal var register=false
 internal val drafts=mutableMapOf<String,String>()
 private val worker=Executors.newSingleThreadExecutor()
 private val handler=Handler(Looper.getMainLooper())
 private var generation=0L
 private var resumed=false
 private var scroll:ScrollView?=null
 private val ticker=object:Runnable{override fun run(){if(resumed){if(session.cookie()==null){if(snapshot!=null){generation++;busy=false;snapshot=null;familyId="";childId="";deviceId="";detail="";render()}}else if(!busy)refresh(quiet=true);handler.postDelayed(this,15000)}}}
 override fun onCreate(state:Bundle?){super.onCreate(state);ui=CareUi(this);session=ManagerSession(this);api=ManagerApi()
  tab=state?.getInt("tab")?:0;childId=state?.getString("child")?:"";familyId=state?.getString("family")?:"";deviceId=state?.getString("device")?:""
  window.statusBarColor=CareUi.BG;window.navigationBarColor=android.graphics.Color.WHITE
  window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  render()
 }
 override fun onResume(){super.onResume();resumed=true;handler.removeCallbacks(ticker);handler.postDelayed(ticker,15000);if(session.cookie()!=null)refresh() else render()}
 override fun onPause(){resumed=false;handler.removeCallbacks(ticker);super.onPause()}
 override fun onSaveInstanceState(out:Bundle){out.putInt("tab",tab);out.putString("child",childId);out.putString("family",familyId);out.putString("device",deviceId);super.onSaveInstanceState(out)}
 override fun onDestroy(){generation++;handler.removeCallbacksAndMessages(null);worker.shutdown();super.onDestroy()}
 internal fun records(kind:String):List<JSONObject> = snapshot?.optJSONArray("records").objects().filter{it.optString("kind")==kind}
 internal fun children()=records("child")
 internal fun devices()=records("device").filter{it.data().optString("childId")==childId}
 internal fun currentChild()=children().find{it.optString("id")==childId}
 internal fun currentDevice()=devices().find{it.optString("id")==deviceId}
 internal fun owner()=snapshot?.optString("role")=="owner"&&snapshot?.optJSONObject("family")!=null
 internal fun can(action:String,id:String=childId):Boolean {
  val grants=mutableMapOf<String,Set<String>>()
  snapshot?.optJSONObject("childPermissions")?.let{p->p.keys().forEach{grants[it]=p.optJSONArray(it).strings().toSet()}}
  return children().any{it.optString("id")==id}&&ManagerAccess.can(snapshot?.optString("role")?:"",grants,id,action)
 }
 internal fun path(endpoint:String):String=endpoint+(if(endpoint.contains('?'))"&" else "?")+"familyId="+URLEncoder.encode(familyId,"UTF-8")
 internal fun whenText(ms:Long):String=if(ms<=0)"Chưa đồng bộ" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.forLanguageTag("vi-VN")).format(Date(ms))
 internal fun roleName()=mapOf("owner" to "Chủ gia đình","parent" to "Phụ huynh","teacher" to "Giáo viên","babysitter" to "Bảo mẫu","caregiver" to "Người chăm sóc")[snapshot?.optString("role")]?:"Thành viên"
 internal fun toast(s:String){notice=s;Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
 internal fun refresh(quiet:Boolean=false){
  if(busy)return
  val requestedDevice=deviceId
  launch(quiet){api.request(if(familyId.isEmpty())"bootstrap" else path("bootstrap")+(if(requestedDevice.isNotEmpty())"&deviceId="+URLEncoder.encode(requestedDevice,"UTF-8") else ""))}.then{data->
   snapshot=data;familyId=data.optJSONObject("family")?.optString("id")?:""
   if(children().none{it.optString("id")==childId})childId=children().firstOrNull()?.optString("id")?:""
   val viewDevice=data.optJSONObject("view")?.optString("deviceId")?:""
   if(devices().none{it.optString("id")==deviceId})deviceId=devices().firstOrNull{it.data().optString("status")!="revoked"}?.optString("id")?:devices().firstOrNull()?.optString("id")?:""
   if(deviceId.isNotEmpty()&&deviceId!=viewDevice){refresh(quiet=true)}else render()
  }
 }
 internal class Pending<T>(private val set:((T)->Unit)->Unit){fun then(callback:(T)->Unit){set(callback)}}
 internal fun <T> launch(quiet:Boolean=false,action:()->T):Pending<T> {
  val mine=++generation;busy=true;if(!quiet)render()
  val cookieAtLaunch=session.cookie()
  return Pending<T>{done->worker.execute{
   val result=runCatching{api.withSession(cookieAtLaunch,action)}
   handler.post{
    if(isDestroyed||isFinishing||mine!=generation)return@post
    busy=false
    result.fold(onSuccess={done(it)},onFailure={e->
     // Failed revalidation removes sensitive snapshots and old grants.
     snapshot=null;detail=""
     if(e is ManagerHttpException&&e.status==401){session.clear();familyId="";childId="";deviceId=""}
     if(e is ManagerHttpException&&e.status==403){familyId="";childId="";deviceId=""}
     notice=when(e){is java.net.SocketTimeoutException->"Kết nối quá lâu. Chưa xác nhận thành công; hãy thử lại.";is java.io.IOException->"Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.";else->e.message?:"Chưa thực hiện được yêu cầu."}
     render()
    })
   }
  }}
 }
 internal fun mutate(endpoint:String,body:JSONObject,method:String="POST",permission:String?=null,id:String=childId,success:String="Đã gửi yêu cầu. Đang cập nhật…"){
  if(busy)return
  if(permission!=null&&!can(permission,id)){toast("Bạn chưa được cấp quyền cho trẻ này.");return}
  val endpointPath=path(endpoint)
  launch{api.request(endpointPath,body,method)}.then{notice=success;refresh()}
 }
 internal fun switchChild(id:String){generation++;busy=false;childId=id;deviceId="";detail="";snapshot?.remove("events");scroll=null;render();refresh(true)}
 internal fun switchFamily(id:String){generation++;busy=false;familyId=id;childId="";deviceId="";snapshot=null;detail="";scroll=null;render();refresh()}
 internal fun confirm(title:String,message:String,action:()->Unit){AlertDialog.Builder(this).setTitle(title).setMessage(message).setNegativeButton("Quay lại",null).setPositiveButton("Xác nhận"){_,_->action()}.show()}
 internal fun signOut(){if(busy)return;confirm("Đăng xuất?","Phiên trên thiết bị này sẽ được xóa."){
  launch{runCatching{api.request("auth/logout",JSONObject())}.isSuccess}.then{revoked->session.clear();snapshot=null;familyId="";childId="";deviceId="";detail="";drafts.clear();notice=if(revoked)"" else "Đã xóa phiên trên máy. Chưa xác nhận thu hồi phiên trên máy chủ.";render()}
 }}
 internal fun render(){
  if(isDestroyed)return
  val oldY=scroll?.scrollY?:0
  val root=ui.column().apply{setBackgroundColor(CareUi.BG)}
  root.setOnApplyWindowInsetsListener{v,i->v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i}
  val signed=session.cookie()!=null
  if(!signed){snapshot=null;familyId="";childId="";deviceId="";detail=""}
  if(signed&&snapshot!=null)managerHeader(root)
  if(busy)root.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{isIndeterminate=true},LinearLayout.LayoutParams(-1,ui.dp(3)))
  val view=ScrollView(this).apply{isFillViewport=true;clipToPadding=false};scroll=view
  val content=ui.column(22);view.addView(content);root.addView(view,LinearLayout.LayoutParams(-1,0,1f))
  if(notice.isNotEmpty()){ui.card(content,if(snapshot==null)0xFFFFF0E6.toInt() else CareUi.MINT,14){ui.text(this,notice,12f,CareUi.INK);if(!busy&&signed&&snapshot==null)ui.button(this,"Thử kết nối lại",false){notice="";refresh()}}}
  when{
   !signed->loginScreen(content)
   snapshot==null->ui.empty(content,"shield",if(busy)"Đang kết nối gia đình" else "Kết nối cần được xác nhận",if(busy)"Dữ liệu của bạn đang được tải an toàn." else "Kết nối lại để cập nhật dữ liệu và quyền truy cập.",if(busy)null else "Tải lại",if(busy)null else {{notice="";refresh()}})
   snapshot?.optJSONObject("family")==null->familySetup(content)
   detail=="device"->deviceScreen(content)
   detail=="audit"->auditScreen(content)
   else->when(tab){0->overviewScreen(content);1->devicesScreen(content);2->notificationsScreen(content);else->familyScreen(content)}
  }
  if(signed&&snapshot==null&&!busy)ui.button(content,"Đăng xuất trên thiết bị",false){signOut()}
  if(signed&&snapshot?.optJSONObject("family")!=null){root.addView(ui.navigation(listOf("Tổng quan","Thiết bị","Thông báo","Gia đình"),listOf("home","device","bell","family"),tab){if(!busy){tab=it;detail="";notice="";scroll=null;render()}})}
  setContentView(root)
  if(oldY>0)view.post{view.scrollTo(0,oldY)}
 }
 @Deprecated("Deprecated in Java") override fun onBackPressed(){if(detail.isNotEmpty()){detail="";scroll=null;render()}else if(tab!=0){tab=0;scroll=null;render()}else super.onBackPressed()}
}
internal fun JSONObject.data():JSONObject=optJSONObject("data")?:this
internal fun JSONArray?.objects():List<JSONObject> = if(this==null)emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}
internal fun JSONArray?.strings():List<String> = if(this==null)emptyList() else (0 until length()).map{optString(it)}
