package vn.familycare.child

import android.content.Context
import android.os.BatteryManager
import org.json.JSONArray
import org.json.JSONObject

class SyncEngine(private val context:Context) {
 companion object { val guard=Any() }
 private val store=SecureStore(context)
 private fun postRelease(api:DeviceApi):String? {
  val raw=store.get("pendingRelease") ?: return null
  val pending=JSONObject(raw)
  val policySent=android.os.SystemClock.elapsedRealtime()
  val now=JSONObject(api.request("device/policy")).getLong("serverTime")+android.os.SystemClock.elapsedRealtime()-policySent
  if(pending.getLong("expiresAt")<=now){
   store.put("releaseRecovery",pending.toString());store.put("pendingRelease","")
   return "Phê duyệt gỡ đã hết hạn. Đã dừng xử lý lệnh cũ; nhờ ba mẹ kiểm tra quản lý trên máy và cấp lại nếu cần."
  }
  if(pending.optString("status")=="executing") {
   val protection=RemovalProtection(context,store)
   val ackSent=android.os.SystemClock.elapsedRealtime()
   val ack=JSONObject(api.request("device/commands/${pending.getString("id")}/results",JSONObject().put("status","acknowledged")))
   val ackNow=ack.getLong("serverTime")+android.os.SystemClock.elapsedRealtime()-ackSent
   if(!ChildRules.verifiedAcknowledgement(ack.optString("status"),pending.getLong("expiresAt"),ackNow)){store.put("releaseRecovery",pending.toString());store.put("pendingRelease","");return "Lệnh gỡ không còn được máy chủ cho phép. Nhờ ba mẹ kiểm tra lại."}
   try {
    if(protection.supported())protection.release()
    protection.verifyReleased()
    pending.put("status","applied")
   }catch(e:Exception){pending.put("status","failed").put("errorCode",e.message?.take(100) ?: "OS_DENIED")}
   store.put("pendingRelease",pending.toString())
  }
  val body=JSONObject().put("status",pending.getString("status"))
  if(pending.has("errorCode"))body.put("errorCode",pending.getString("errorCode"))
  val result=JSONObject(api.request("device/commands/${pending.getString("id")}/results",body))
  store.put("pendingRelease", "")
  if(result.optString("status")=="expired"){
   store.put("releaseRecovery",pending.toString())
   return "Kết quả gỡ đến máy chủ sau khi phê duyệt hết hạn. Nhờ ba mẹ kiểm tra trực tiếp trạng thái quản lý trên máy."
  }
  if(result.optBoolean("credentialRevoked")) {
   store.clear();store.put("status","Ba mẹ đã cho phép gỡ. Quản lý đã được giải phóng; có thể gỡ ứng dụng trong Cài đặt Android.")
   return "Đã giải phóng quản lý theo phê duyệt của ba mẹ."
  }
  return "Android chưa giải phóng quản lý: ${pending.optString("errorCode")}. Nhờ ba mẹ hoặc quản trị viên hỗ trợ."
 }
 fun sync():String = synchronized(guard) {
  try {
   val api=DeviceApi(store.get("server") ?: error("Hãy ghép thiết bị trước."),store.token() ?: error("Hãy ghép thiết bị trước."))
   if(!store.get("pendingRelease").isNullOrEmpty()) {
    val result=postRelease(api) ?: "Đang xác nhận gỡ."
    store.put("status",result);return@synchronized result
   }
   val enforcer=PolicyEnforcer(context,store);val telemetry=Telemetry(context,store)
   val clockElapsed=android.os.SystemClock.elapsedRealtime()
   val policy=JSONObject(api.request("device/policy"))
   val clockServer=policy.getLong("serverTime")
   fun serverNow()=clockServer+android.os.SystemClock.elapsedRealtime()-clockElapsed
   val previous=JSONObject(store.get("policy") ?: "{}")
   check(policy.optInt("version")>=previous.optInt("version")){ "Máy chủ trả quy tắc cũ. Hãy thử lại." }
   store.put("policy",policy.toString())
   // Quota accounting stays local even while the parent pauses uploads.
   telemetry.collect(policy,localManagement=true)
   SharingControl.apply(context,store,policy)
   var telemetryError:String?=null
   if(telemetry.sharing()) {
    try {telemetry.flush(api)}catch(e:DeviceRevokedException){throw e}catch(e:Exception){telemetryError=e.message}
    telemetry.collect(policy)
    if(telemetryError==null)try{telemetry.flush(api)}catch(e:DeviceRevokedException){throw e}catch(e:Exception){telemetryError=e.message}
   }
   var policyError:String?=null
   try{enforcer.apply(policy)}catch(e:Exception){policyError=e.message ?: "OS_DENIED"}
   store.put("policyError",policyError ?: "")
   val location=LocationCollector(context,store);val protection=RemovalProtection(context,store)
   val cap=JSONObject().put("app_block",if(enforcer.supported())"supported" else "enrollment_required")
    .put("usage",if(!telemetry.sharing())"temporarily_unavailable" else if(telemetry.usageAllowed())"supported" else "permission_required")
    .put("calls",if(!telemetry.sharing())"temporarily_unavailable" else if(telemetry.permission(android.Manifest.permission.READ_CALL_LOG))"supported" else "permission_required")
    .put("location",if(!telemetry.sharing())"temporarily_unavailable" else if(!location.allowed())"permission_required" else if(location.providers().isEmpty())"temporarily_unavailable" else "supported")
    .put("lock",if((context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager).isAdminActive(android.content.ComponentName(context,CareAdminReceiver::class.java)))"supported" else "permission_required")
    .put("uninstall_protection",if(protection.supported())"supported" else "enrollment_required")
   cap.put("location_refresh",cap.getString("location"))
   val heartbeat=JSONObject().put("capabilities",cap).put("sharingActive",telemetry.sharing()).put("uninstallProtection",protection.state()).put("policyError",policyError ?: JSONObject.NULL)
   val application=enforcer.stateReport(policy,telemetry.sharing());application.keys().forEach{key->heartbeat.put(key,application.get(key))}
   if(telemetry.sharing()) {
    val apps=JSONArray();enforcer.installed().take(1000).forEach{apps.put(JSONObject().put("packageId",it.first).put("name",it.second.take(200)))}
    if(telemetry.sharing())heartbeat.put("installedApps",apps).put("battery",(context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0,100))
   }
   val applied=store.get("appliedVersion")?.toIntOrNull() ?: 0
   if(applied>0&&policyError==null)heartbeat.put("appliedPolicyVersion",applied)
   if(!telemetry.sharing()){heartbeat.put("sharingActive",false);heartbeat.remove("installedApps");heartbeat.remove("battery");val control=enforcer.stateReport(policy,false);control.keys().forEach{key->heartbeat.put(key,control.get(key))}}
   api.request("device/heartbeat",heartbeat)
   enforcer.rememberTargets(policy)
   val journal=JSONObject(store.get("commandResults") ?: "{}")
   for(id in journal.keys().asSequence().toList()){
    val result=journal.getJSONObject(id)
    if(result.optLong("expiresAt")>serverNow()){
     if(result.optString("status")=="executing")result.put("status","failed").put("errorCode","INTERRUPTED_EXECUTION_NOT_REPEATED")
     api.request("device/commands/$id/results",result)
    }
    journal.remove(id);store.put("commandResults",journal.toString())
   }
   val commands=JSONArray(api.request("device/commands"))
   for(i in 0 until commands.length()) {
    val record=commands.getJSONObject(i);val command=record.optJSONObject("data") ?: record;val id=record.getString("id")
    if(command.optLong("expiresAt",0)<=serverNow())continue
    val ackSent=android.os.SystemClock.elapsedRealtime()
    val ack=JSONObject(api.request("device/commands/$id/results",JSONObject().put("status","acknowledged")))
    val ackNow=ack.getLong("serverTime")+android.os.SystemClock.elapsedRealtime()-ackSent
    if(!ChildRules.verifiedAcknowledgement(ack.optString("status"),command.getLong("expiresAt"),maxOf(serverNow(),ackNow)))continue
    command.put("status",ack.getString("status"))
    if(command.optString("type")=="ALLOW_REMOVAL") {
     check(ChildRules.canRelease("ALLOW_REMOVAL",command.getString("status"),command.getLong("expiresAt"),serverNow(),protection.supported())){ "Phê duyệt gỡ không còn phù hợp. Nhờ ba mẹ kiểm tra." }
     store.put("sharing","false")
     store.put("pendingRelease",JSONObject().put("id",id).put("status","executing").put("expiresAt",command.getLong("expiresAt")).toString())
     val result=postRelease(api) ?: "Đang xác nhận gỡ.";store.put("status",result);return@synchronized result
    }
    var failure:String?=null
    journal.put(id,JSONObject().put("status","executing").put("expiresAt",command.getLong("expiresAt")));store.put("commandResults",journal.toString())
    try{when(command.getString("type")){
     "LOCK_SCREEN"->enforcer.lock()
     "ENABLE_UNINSTALL_PROTECTION"->protection.enable()
     "REFRESH_LOCATION"->{val eventId=location.capture();telemetry.flush(api);check(telemetry.delivery(eventId)=="accepted"){"LOCATION_DELIVERY_NOT_CONFIRMED"}}
     "APPLY_POLICY","UPDATE_POLICY","SYNC_POLICY"->enforcer.apply(policy)
     else->error("COMMAND_UNSUPPORTED")
    }}catch(e:Exception){failure=e.message ?: "OS_DENIED"}
    val result=JSONObject().put("status",if(failure==null)"applied" else "failed").put("expiresAt",command.getLong("expiresAt"))
    if(failure!=null)result.put("errorCode",failure.take(100))
    journal.put(id,result);store.put("commandResults",journal.toString())
    api.request("device/commands/$id/results",result)
    journal.remove(id);store.put("commandResults",journal.toString())
   }
   store.put("lastSync",System.currentTimeMillis().toString())
   store.put("syncFailures","0")
   val result=if(telemetryError!=null)"Quy tắc đã cập nhật. Dữ liệu đang chờ gửi lại: $telemetryError" else if(!telemetry.sharing())"Đã cập nhật quy tắc. Chia sẻ dữ liệu đang dừng." else "Đã đồng bộ với gia đình."
   store.put("status",result);result
  }catch(e:DeviceRevokedException){
   DeviceSession.revoke(context,e.message ?: "Thiết bị đã bị thu hồi.");throw e
  }
 }
}
