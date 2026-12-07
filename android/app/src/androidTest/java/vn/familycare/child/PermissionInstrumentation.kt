package vn.familycare.child

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import org.json.JSONObject

/** Consent/permission regressions, only on an unpaired disposable emulator. */
internal fun runPermissionSuite(test:Instrumentation,args:Bundle){with(test){Thread{
 val store=SecureStore(targetContext);var count=0;var ownsTestSession=false
 fun verify(value:Boolean,why:String){count++;check(value){why};sendStatus(0,Bundle().apply{putString("stream","Permission check $count passed: $why\n")})}
 fun await(why:String,condition:()->Boolean){val end=System.currentTimeMillis()+15000;while(System.currentTimeMillis()<end){if(condition())return;Thread.sleep(100)};error(why)}
 fun runningSince():Long=(targetContext.getSystemService(Activity.ACTIVITY_SERVICE) as ActivityManager).getRunningServices(100).firstOrNull{it.service.className==SyncService::class.java.name}?.activeSince?:-1
 fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{views(v.getChildAt(it))}else emptyList()
 try{
  check(store.token()==null){"Permission suite requires an unpaired disposable emulator."}
  if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.grantRuntimePermission(targetContext.packageName,Manifest.permission.POST_NOTIFICATIONS)
  store.clear();ownsTestSession=true;store.put("server",args.getString("stub")?:"http://10.0.2.2:5199");store.saveToken("a".repeat(64));store.put("sharing","false")
  store.put("policy",JSONObject().put("version",1).put("dailyLimitMinutes",120).put("timezone","Asia/Ho_Chi_Minh").toString())
  DeviceApi(store.get("server")!!).request("test/mode",JSONObject().put("mode","permissions"))
  val activity=startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
  await("Child Activity never became visible"){activity.hasWindowFocus()}
  fun deviceTab(){runOnMainSync{views(activity.window.decorView).first{it.contentDescription?.toString()=="Thiết bị"&&it.isClickable}.performClick()}}
  fun disabled(label:String):Boolean{var ok=false;runOnMainSync{ok=views(activity.window.decorView).filterIsInstance<Button>().any{it.text.toString()==label&&!it.isEnabled}};return ok}
  deviceTab()
  verify(disabled("Đã cấp quyền thông báo"),"granted notification permission is visibly completed and disabled")
  runOnMainSync{store.put("sharing","true");targetContext.startForegroundService(Intent(targetContext,SyncService::class.java))}
  await("Sharing service did not start"){SyncService.running}
  val started=runningSince();val consent=ChildWork.sharingGeneration.get()
  verify(started>0,"explicit sharing session is active")
  runOnMainSync{activity.onRequestPermissionsResult(31,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),intArrayOf(PackageManager.PERMISSION_DENIED,PackageManager.PERMISSION_DENIED))}
  Thread.sleep(500)
  verify(SyncService.running&&store.get("sharing")=="true","denying optional location keeps the existing sharing session")
  verify(ChildWork.sharingGeneration.get()==consent&&runningSince()==started,"permission result does not restart service or replace consent")
  uiAutomation.grantRuntimePermission(targetContext.packageName,Manifest.permission.ACCESS_COARSE_LOCATION)
  uiAutomation.grantRuntimePermission(targetContext.packageName,Manifest.permission.ACCESS_FINE_LOCATION)
  runOnMainSync{activity.onRequestPermissionsResult(31,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),intArrayOf(PackageManager.PERMISSION_GRANTED,PackageManager.PERMISSION_GRANTED))}
  Thread.sleep(500)
  verify(SyncService.running&&store.get("sharing")=="true"&&runningSince()==started,"granting location keeps the same foreground service")
  verify(disabled("Đã cấp vị trí chính xác"),"granting location immediately disables its completed permission button")
  await("Newly granted location was not registered without toggling sharing"){store.get("lastLocation")!=null}
  verify(JSONObject(store.get("lastLocation")!!).optBoolean("mock"),"new location permission takes effect with actual emulator GPS callbacks")
  val marker=JSONObject(store.get("lastLocation")!!)
  val latestFix=android.location.Location(android.location.LocationManager.GPS_PROVIDER).apply{latitude=marker.getDouble("lat");longitude=marker.getDouble("lng");accuracy=marker.getDouble("accuracy").toFloat();time=System.currentTimeMillis();elapsedRealtimeNanos=android.os.SystemClock.elapsedRealtimeNanos()}
  val event=synchronized(SyncEngine.guard){val collected=LocationCollector(targetContext,store).accept(latestFix)!!;org.json.JSONArray(JSONObject(store.get("telemetry")!!).getJSONArray("queue").toString()).let{q->(0 until q.length()).map{q.getJSONObject(it)}.first{it.optString("eventId")==collected}}}
  verify(event.getJSONObject("payload").optBoolean("mock"),"emulator provenance is included in uploaded location, not only local UI")
  verify(event.getJSONObject("payload").optString("provider")=="gps","uploaded location carries the actual Android provider")
  runOnMainSync{activity.onRequestPermissionsResult(32,arrayOf(Manifest.permission.READ_CALL_LOG),intArrayOf(PackageManager.PERMISSION_DENIED))}
  Thread.sleep(300)
  verify(SyncService.running&&store.get("sharing")=="true","denying optional call-log permission does not stop sharing")
  runOnMainSync{targetContext.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(500)
  runOnMainSync{targetContext.startActivity(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(500)
  verify(SyncService.running&&store.get("sharing")=="true"&&runningSince()==started,"returning from Android Settings preserves the running session")
  var forbidden=false;runOnMainSync{forbidden=views(activity.window.decorView).filterIsInstance<Button>().any{it.text.toString().contains("Dừng chia sẻ")||it.text.toString().contains("Gỡ ghép")}}
  verify(!forbidden,"child UI cannot stop sharing or unpair itself")
  DeviceApi(store.get("server")!!).request("test/mode",JSONObject().put("mode","parentPaused"));SyncEngine(targetContext).sync()
  verify(SyncService.running&&store.get("sharing")=="false"&&runningSince()==started,"parent can pause data while device management keeps running")
  android.os.ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand("appops set ${targetContext.packageName} GET_USAGE_STATS allow")).use{it.readBytes()}
  val telemetry=Telemetry(targetContext,store);await("Usage access grant failed"){telemetry.usageAllowed()};telemetry.resetCollection();val queued=telemetry.pendingCount()
  deviceTab();await("Usage permission UI did not update"){disabled("Đã cấp quyền thời gian sử dụng")}
  runOnMainSync{targetContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(2500)
  runOnMainSync{targetContext.startActivity(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};Thread.sleep(500)
  SyncEngine(targetContext).sync()
  verify(telemetry.totals(JSONObject(store.get("policy")!!)).optDouble("com.android.settings",0.0)>0,"paused upload still accounts real local usage for quota enforcement")
  verify(telemetry.pendingCount()==queued,"paused local quota usage never enters telemetry upload queue")
  runOnMainSync{activity.onRequestPermissionsResult(31,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),intArrayOf(PackageManager.PERMISSION_GRANTED))}
  Thread.sleep(500)
  verify(SyncService.running&&store.get("sharing")=="false","permission callbacks cannot override the parent's paused policy")
  DeviceApi(store.get("server")!!).request("test/mode",JSONObject().put("mode","permissions"));SyncEngine(targetContext).sync()
  verify(SyncService.running&&store.get("sharing")=="true"&&runningSince()==started,"only parent policy resumes sharing without restarting management")
  finish(Activity.RESULT_OK,Bundle().apply{putString("stream","Permission sharing regression: $count assertions passed\n")})
 }catch(e:Throwable){finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",e.stackTraceToString())})}
 finally{if(ownsTestSession){store.put("sharing","false");targetContext.stopService(Intent(targetContext,SyncService::class.java));store.clear()}}
}.start()}}
