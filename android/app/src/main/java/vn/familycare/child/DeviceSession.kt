package vn.familycare.child

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

/** Never let one family's queued events or pending actions enter a new enrollment. */
object DeviceSession {
 fun revoke(context:Context,message:String){
  val store=SecureStore(context);store.put("sharing","false")
  var recovery=false
  try{PolicyEnforcer(context,store).clear()}catch(_:Exception){recovery=true}
  val suspended=store.get("suspended") ?: "[]"
  val manager=context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
  recovery=recovery||RemovalProtection(context,store).supported()||manager.isAdminActive(ComponentName(context,CareAdminReceiver::class.java))
  store.clear()
  if(recovery){store.put("suspended",suspended);store.put("recoveryRequired","true")}
  store.put("status",message)
 }
 fun verifyRecovery(context:Context):String {
  val store=SecureStore(context)
  PolicyEnforcer(context,store).clear()
  val manager=context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
  check(!RemovalProtection(context,store).supported()&&!manager.isAdminActive(ComponentName(context,CareAdminReceiver::class.java))){"Nhờ quản trị viên giải phóng Device/Profile Owner hoặc tắt quyền quản trị ứng dụng trong Cài đặt Android."}
  store.clear();return "Đã kiểm tra phục hồi. Có thể ghép lại với gia đình."
 }
}
