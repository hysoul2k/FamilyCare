package vn.familycare.child

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Foreground user actions. Persist IDs before sending so a lost response can be retried safely. */
class ChildActions(private val context:Context) {
 private val store=SecureStore(context)
 private fun api()=DeviceApi(store.get("server") ?: error("Hãy ghép thiết bị trước."),store.token() ?: error("Hãy ghép thiết bị trước."))
 private fun requestId(key:String,payload:String):String {
  val old=JSONObject(store.get(key) ?: "{}")
  if(old.optString("payload")==payload&&old.has("id"))return old.getString("id")
  val id=UUID.randomUUID().toString();store.put(key,JSONObject().put("id",id).put("payload",payload).toString());return id
 }
 fun timeRequest(minutes:Int,reason:String):String = synchronized(SyncEngine.guard) {
  check(ChildRules.validTimeRequest(minutes,reason)){"Chọn 5, 15 hoặc 30 phút và nhập lý do tối đa 500 ký tự."}
  val body=JSONObject().put("minutes",minutes).put("reason",reason.trim())
  body.put("clientRequestId",requestId("pendingTime",body.toString()))
  api().request("device/time-requests",body);store.put("pendingTime","{}")
  val history=try{refreshHistory();""}catch(_:Exception){" Lịch sử chưa tải được; yêu cầu đã gửi thành công, không cần gửi lại."}
  "Đã gửi yêu cầu thêm $minutes phút. Chờ ba mẹ trả lời.$history"
 }
 fun removalRequest(reason:String):String = synchronized(SyncEngine.guard) {
  check(reason.trim().length in 1..500){"Nhập lý do từ 1 đến 500 ký tự."}
  val body=JSONObject().put("reason",reason.trim());body.put("clientRequestId",requestId("pendingRemoval",body.toString()))
  api().request("device/removal-requests",body);store.put("pendingRemoval","{}")
  val history=try{refreshHistory();""}catch(_:Exception){" Lịch sử chưa tải được; yêu cầu đã gửi thành công, không cần gửi lại."}
  "Đã gửi yêu cầu gỡ ứng dụng. Chờ ba mẹ duyệt.$history"
 }
 fun refreshHistory():String = synchronized(SyncEngine.guard) {
  store.put("timeHistory",api().request("device/time-requests"))
  store.put("removalHistory",api().request("device/removal-requests"))
  "Đã cập nhật lịch sử yêu cầu."
 }
 fun sos(message:String):String = synchronized(SyncEngine.guard) {
  check(message.trim().length<=500){"Lời nhắn tối đa 500 ký tự."}
  val receipt=JSONObject(api().request("device/sos",JSONObject().put("message",message.trim().ifEmpty{"Con cần ba mẹ hỗ trợ."})))
  check(receipt.has("id")){"Chưa xác nhận gửi SOS."};store.put("lastSos",System.currentTimeMillis().toString())
  "Máy chủ đã nhận SOS. Ba mẹ cần mở ứng dụng để xem; chưa xác nhận ba mẹ đã đọc. Nếu cần ngay, hãy gọi điện."
 }
 fun shareLocation():String = synchronized(SyncEngine.guard) {
  val telemetry=Telemetry(context,store);check(telemetry.sharing()){ "Chia sẻ chưa được bật theo chính sách của ba mẹ hoặc còn thiếu quyền thông báo." }
  store.put("locationStatus","Đang lấy vị trí hiện tại từ Android…")
  try{
   val eventId=LocationCollector(context,store).capture();telemetry.flush(api())
   val result=when(telemetry.delivery(eventId)){"accepted"->"Máy chủ đã nhận vị trí.";"dropped"->"Vị trí chưa được máy chủ chấp nhận. Kiểm tra trạng thái đồng bộ.";else->"Đã lấy vị trí; đang chờ gửi. Xem trạng thái đồng bộ."}
   store.put("locationStatus",result);result
  }catch(e:Exception){store.put("locationStatus",e.message?:"Chưa lấy hoặc gửi được vị trí. Kiểm tra GPS và kết nối mạng.");throw e}
 }
}
