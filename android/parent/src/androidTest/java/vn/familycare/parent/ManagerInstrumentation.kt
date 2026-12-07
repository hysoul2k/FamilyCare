package vn.familycare.parent

import android.app.Instrumentation
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import java.util.concurrent.atomic.AtomicReference
import java.io.File
import java.io.FileOutputStream

/** Exercises packaged native UI against the actual configured backend. Dedicated emulator only. */
class ManagerInstrumentation:Instrumentation(){
 private var args=Bundle()
 private lateinit var activity:MainActivity
 override fun onCreate(arguments:Bundle?){super.onCreate(arguments);args=arguments?:Bundle();start()}
 override fun onStart(){
  val result=Bundle()
  try{
   activity=startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
   await{activity.session.cookie()==null&&!activity.busy}
   val body=org.json.JSONObject().put("email",args.getString("email")).put("password",args.getString("password"))
   val ignoredReply=activity.api.authenticate("auth/login",body)
   check(onUi{activity.session.cookie()==null}){"Unaccepted auth response persisted a session"}
   onUi{activity.session.save(ignoredReply.cookie)}
   val current=onUi{activity.session.cookie()}
   val failure=runCatching{activity.api.withSession("fc_session="+"a".repeat(64)){activity.api.request("bootstrap")}}.exceptionOrNull()
   check(failure is ManagerHttpException&&failure.status==401)
   check(onUi{activity.session.cookie()==current}){"Old 401 cleared the newer session"}
   onUi{activity.session.clear()}
   type("Email",args.getString("email")?:error("email required"));type("Mật khẩu",args.getString("password")?:error("password required"))
   Thread.sleep(16000)
   check(onUi{all(activity.window.decorView).filterIsInstance<EditText>().first{it.hint.toString()=="Email"}.text.toString()==args.getString("email")}){"Signed-out ticker discarded login input"}
   click("Đăng nhập");await{activity.snapshot!=null&&!activity.busy}
   if(args.getString("readonly")=="true"){
    check(onUi{!activity.owner()&&activity.can("usage.read")&&!activity.can("policy.write")&&!activity.can("device.enroll")}){"Read-only role escalated"}
    val device=onUi{activity.currentDevice()?:error("Missing permitted device")}
    check(!device.data().has("policy")){"Policy leaked to read-only role"}
    val cookie=onUi{activity.session.cookie()}
    val endpoint=onUi{activity.path("devices/${device.optString("id")}/policy")}
    val denied=runCatching{activity.api.withSession(cookie){activity.api.request(endpoint,org.json.JSONObject().put("expectedVersion",1).put("policy",org.json.JSONObject()),"PUT")}}.exceptionOrNull()
    check(denied is ManagerHttpException&&denied.status==403){"Direct native policy write was not denied"}
    onUi{activity.session.clear()};await{activity.snapshot==null&&findText("Đăng nhập")!=null}
    result.putString("stream","Read-only native manager: scoped UI, hidden policy, direct 403 and session expiry passed\n")
    finish(Activity.RESULT_OK,result);return
   }
   check(onUi{activity.owner()}){"Expected owner snapshot"}
   click("Thiết bị");await{findText("Kết nối thiết bị")!=null||findText("+ Kết nối thêm thiết bị")!=null}
   onUi{activity.tab=0;activity.render()}
   check(onUi{activity.can("policy.write")}){"Owner cannot manage own child"}
   check(onUi{!activity.can("policy.write","unknown-child")}){"Unknown child authorized"}
   // Verify native data source and scoped state; no WebView exists anywhere in the tree.
   check(onUi{all(activity.window.decorView).none{it is android.webkit.WebView}}){"Manager still uses WebView"}
   screenshot("manager-overview")
   click("Thông báo");await{findText("Cho phép thêm giờ")!=null};click("Cho phép thêm giờ")
   Thread.sleep(200)
   val confirm=uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("Xác nhận").firstOrNull{it.isClickable}?:error("Missing approval confirmation")
   check(confirm.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
   await{!activity.busy&&activity.records("time_request").any{it.data().optString("status")=="approved"}}
   screenshot("manager-requests")
   onUi{activity.tab=1;activity.detail="device";activity.render()};screenshot("manager-device")
   onUi{activity.tab=3;activity.detail="";activity.render()};screenshot("manager-family")
   if(args.getString("keepSession")!="true"){
    onUi{activity.session.clear()}
    await{activity.snapshot==null&&findText("Đăng nhập")!=null}
   }
   result.putString("stream","Native manager: login, bootstrap, scoped access, time approval, navigation, stale auth/401, session expiry and packaged UI passed\n")
   finish(Activity.RESULT_OK,result)
  }catch(t:Throwable){result.putString("stream","FAIL: ${t.stackTraceToString()}\n");finish(Activity.RESULT_CANCELED,result)}
 }
 private fun <T> onUi(action:()->T):T{val value=AtomicReference<T>();val error=AtomicReference<Throwable>();runOnMainSync{try{value.set(action())}catch(t:Throwable){error.set(t)}};error.get()?.let{throw it};return value.get()}
 private fun screenshot(name:String){Thread.sleep(350);val bitmap=uiAutomation.takeScreenshot()?:error("Screenshot unavailable");FileOutputStream(File(targetContext.getExternalFilesDir(null),"$name.png")).use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
 private fun await(condition:()->Boolean){val until=System.currentTimeMillis()+40000;while(System.currentTimeMillis()<until){if(onUi(condition))return;Thread.sleep(150)};error("Timed out waiting for native screen")}
 private fun all(view:View):List<View> = listOf(view)+if(view is ViewGroup)(0 until view.childCount).flatMap{all(view.getChildAt(it))}else emptyList()
 private fun findText(text:String)=all(activity.window.decorView).filterIsInstance<TextView>().firstOrNull{it.text.toString()==text}
 private fun type(hint:String,value:String)=onUi{val field=all(activity.window.decorView).filterIsInstance<EditText>().first{it.hint.toString()==hint};field.setText(value)}
 private fun click(text:String)=onUi{val view=findText(text)?:error("Missing control: $text");var target:View?=view;while(target!=null&&!target.isClickable)target=target.parent as? View;check(target?.performClick()==true){"Cannot click $text"}}
}
