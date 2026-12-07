package vn.familycare.child

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/** Runs only in the separate test APK, against a disposable emulator and local fault server. */
class ChildInstrumentation:Instrumentation() {
 private lateinit var args:Bundle
 private var assertions=0
 private fun verify(value:Boolean,why:String){assertions++;check(value){why}}
 override fun onCreate(arguments:Bundle?){super.onCreate(arguments);args=arguments ?: Bundle();start()}
 override fun onStart(){
  if(args.getString("suite")=="permissions"){runPermissionSuite(this,args);return}
  if(args.getString("suite")=="live"){runLiveSuite(this,args);return}
  if(args.getString("suite")=="cleanup"){
   Thread{try{
    targetContext.stopService(android.content.Intent(targetContext,SyncService::class.java))
    val store=SecureStore(targetContext)
    if(store.token()!=null)try{SyncEngine(targetContext).sync();error("Test credential should already be revoked")}catch(_:DeviceRevokedException){}
    check(store.token()==null&&store.get("telemetry")==null)
    finish(Activity.RESULT_OK,Bundle().apply{putString("stream","Test session cleanup passed\n")})
   }catch(e:Throwable){finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",e.stackTraceToString())})}}.start();return
  }
  Thread{
  val log=StringBuilder()
  try{
   val store=SecureStore(targetContext)
   check(store.token()==null){"Use a fresh disposable emulator without a paired child account."}
   val stub=args.getString("stub") ?: "http://10.0.2.2:5199"
   val transport=DeviceApi(stub,"a".repeat(64))
   val releaseAction=java.util.concurrent.CountDownLatch(1)
   verify(ChildWork.submit{releaseAction.await();"Retained action complete"},"first process-owned action starts")
   verify(!ChildWork.submit{"duplicate"},"another Activity cannot submit while action is running")
   releaseAction.countDown();repeat(100){if(ChildWork.busy)Thread.sleep(10)}
   verify(!ChildWork.busy&&ChildWork.result=="Retained action complete","retained operation completes exactly once")
   val appReport=PolicyEnforcer(targetContext,store).stateReport(JSONObject().put("version",1).put("blockedPackages",JSONArray()).put("appLimits",JSONObject()),false)
   verify(appReport.getString("managementMode")=="none","ordinary emulator does not pretend to be device owner")
   verify(appReport.getJSONArray("appStates").length()==0,"stopped-sharing control report does not enumerate installed apps")
   store.put("suspended","[\"private.discovered.app\"]")
   verify(PolicyEnforcer(targetContext,store).stateReport(JSONObject().put("version",1),false).getJSONArray("appStates").length()==0,"quota suspension never leaks discovered inventory while sharing is stopped")
   store.put("suspended","[]")
   fun mode(name:String){store.clear();store.put("server",stub);store.saveToken("a".repeat(64));store.put("sharing","false");transport.request("test/mode",JSONObject().put("mode",name))}
   mode("historyFailure")
   val receipt=ChildActions(targetContext).timeRequest(15,"Native test reason")
   verify(receipt.startsWith("Đã gửi yêu cầu"),"confirmed POST remains confirmed after history error")
   verify(JSONObject(store.get("pendingTime") ?: "{}").length()==0,"confirmed request UUID cleared")
   mode("lostPost")
   try{ChildActions(targetContext).timeRequest(15,"Retry native test");error("first response should fail")}catch(_:DeviceHttpException){}
   val pending=JSONObject(store.get("pendingTime")!!).getString("id")
   ChildActions(targetContext).timeRequest(15,"Retry native test")
   val state=JSONObject(transport.request("test/state"))
   verify(state.getInt("uniqueTimeRequests")==1,"lost response retry does not create duplicate request")
   verify(state.getString("lastTimeId")==pending,"retry preserves UUID")
   mode("expiredAck");SyncEngine(targetContext).sync()
   verify(store.get("pendingRelease").isNullOrEmpty(),"expired server ACK never releases management")
   verify(JSONObject(transport.request("test/state")).getInt("terminalResults")==0,"expired ACK has no applied result")
   mode("journalLoss")
   try{SyncEngine(targetContext).sync();error("terminal response should fail")}catch(_:DeviceHttpException){}
   verify(JSONObject(store.get("commandResults") ?: "{}").has("command-1"),"terminal command persisted before network result")
   SyncEngine(targetContext).sync()
   verify(JSONObject(transport.request("test/state")).getInt("ackCount")==1,"retry sends cached result without executing command again")
   verify(JSONObject(store.get("commandResults") ?: "{}").length()==0,"confirmed journal cleared")
   mode("normal")
   store.put("pendingRelease",JSONObject().put("id","old").put("status","executing").put("expiresAt",System.currentTimeMillis()-10000).toString())
   SyncEngine(targetContext).sync()
   verify(store.get("pendingRelease").isNullOrEmpty()&&!store.get("releaseRecovery").isNullOrEmpty(),"expired release archived rather than blocking sync forever")
   SyncEngine(targetContext).sync();verify(store.get("lastSync")!=null,"normal control resumes after expired release")
   mode("normal")
   val telemetry=Telemetry(targetContext,store)
   val eventId="private-call-test"
   store.put("sharing","true")
   store.put("telemetry",JSONObject().put("queue",JSONArray().put(JSONObject().put("eventId",eventId).put("kind","call").put("capturedAt",System.currentTimeMillis()).put("payload",JSONObject().put("number","test").put("direction","missed").put("duration",0)))).toString())
   telemetry.flush(transport)
   verify(telemetry.pendingCount()==1,"call backlog retained without current call permission")
   verify(JSONObject(transport.request("test/state")).getInt("eventPosts")==0,"permission denied backlog never sent")
   mode("revoke")
   store.put("telemetry","{\"queue\":[{\"private\":true}]}");store.put("lastLocation","{\"private\":true}");store.put("timeHistory","[]");store.put("pendingTime","{\"id\":\"old\"}")
   try{SyncEngine(targetContext).sync();error("revocation expected")}catch(_:DeviceRevokedException){}
   verify(store.token()==null&&store.get("telemetry")==null&&store.get("lastLocation")==null&&store.get("timeHistory")==null&&store.get("pendingTime")==null,"revocation erases prior family data and pending actions")
   store.clear()
   log.append("Native fault scenarios: $assertions assertions passed\n")
   finish(Activity.RESULT_OK,Bundle().apply{putString("stream",log.toString())})
  }catch(e:Throwable){log.append(e.stackTraceToString());finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",log.toString())})}
 }.start()}
}
