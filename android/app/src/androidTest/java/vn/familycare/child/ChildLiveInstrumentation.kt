package vn.familycare.child

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

/** End-to-end against a disposable Family Care test household; simulated GPS is explicitly labeled. */
internal fun runLiveSuite(instrumentation:Instrumentation,args:Bundle) {with(instrumentation){Thread{
  var activity:Activity?=null
  var count=0
  fun verify(value:Boolean,why:String){count++;check(value){why};sendStatus(0,Bundle().apply{putString("stream","Live check $count passed: $why\n")})}
  val watchdog=Thread{try{Thread.sleep(45000);sendStatus(0,Bundle().apply{putString("stream","Live watchdog:\n"+Thread.getAllStackTraces().entries.joinToString("\n"){(thread,stack)->thread.name+"\n"+stack.joinToString("\n")})})}catch(_:InterruptedException){}}
  watchdog.isDaemon=true;watchdog.start()
  val store=SecureStore(targetContext)
  try{
   check(store.token()==null){"Use a fresh, unpaired disposable emulator."}
   val server=args.getString("server") ?: "http://10.0.2.2:5173"
   val enrolled=JSONObject(DeviceApi(server).request("device/enroll",JSONObject().put("code",args.getString("code")).put("name","Child native live test emulator").put("platform","Android")))
   store.clear();store.put("server",server);store.put("deviceId",enrolled.getString("deviceId"));store.put("deviceName","Emulator kiểm thử");store.put("policy",enrolled.getJSONObject("policy").toString());store.saveToken(enrolled.getString("token"));store.put("sharing","false")
   SyncEngine(targetContext).sync();verify(store.get("lastSync")!=null,"policy + non-sharing heartbeat")
   verify(ChildActions(targetContext).timeRequest(5,"Con hoàn thành bài học trong kiểm thử").startsWith("Đã gửi"),"time request accepted by live API")
   verify(JSONArray(store.get("timeHistory")!!).length()==1,"native parsed live time history")
   verify(ChildActions(targetContext).sos("Kiểm thử SOS từ emulator").startsWith("Máy chủ đã nhận"),"live SOS receipt")
   verify(ChildActions(targetContext).removalRequest("Kiểm thử luồng xin gỡ").startsWith("Đã gửi"),"live removal request")
   activity=startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync()
   Telemetry(targetContext,store).resetCollection();store.put("sharing","true")
   runOnMainSync{targetContext.startForegroundService(Intent(targetContext,SyncService::class.java))}
   repeat(30){if(!SyncService.running)Thread.sleep(100)}
   verify(SyncService.running,"foreground service started while Activity visible")
   val location=ChildActions(targetContext).shareLocation()
   verify(location=="Máy chủ đã nhận vị trí.","own captured location ID acknowledged by live backend: $location")
   verify(JSONObject(store.get("lastLocation")!!).optBoolean("mock"),"emulator location explicitly labeled simulated")
   runOnMainSync{targetContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(6000)
   // Bringing an existing task forward does not create an Activity for startActivitySync's monitor.
   runOnMainSync{targetContext.startActivity(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(700);waitForIdleSync()
   SyncEngine(targetContext).sync()
   val totals=Telemetry(targetContext,store).totals(JSONObject(store.get("policy")!!))
   verify(totals.optDouble("com.android.settings",0.0)>0,"actual Settings usage collected from emulator OS")
   store.put("sharing","false");runOnMainSync{targetContext.stopService(Intent(targetContext,SyncService::class.java))};Thread.sleep(400)
   SyncEngine(targetContext).sync();verify(!SyncService.running&&store.get("sharing")=="false","stopped-sharing policy sync remains available")
   watchdog.interrupt();finish(Activity.RESULT_OK,Bundle().apply{putString("stream","Live child integration: $count assertions passed\n")})
  }catch(e:Throwable){watchdog.interrupt();store.put("sharing","false");targetContext.stopService(Intent(targetContext,SyncService::class.java));finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",e.stackTraceToString())})}
 }.start()}
}
