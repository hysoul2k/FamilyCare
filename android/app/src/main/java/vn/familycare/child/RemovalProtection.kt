package vn.familycare.child

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

/** Uses only OS management already granted to this app; never enrolls or resets a device. */
class RemovalProtection(private val context:Context,private val store:SecureStore) {
 private val manager=context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
 private val admin=ComponentName(context,CareAdminReceiver::class.java)
 fun supported()=manager.isDeviceOwnerApp(context.packageName)||manager.isProfileOwnerApp(context.packageName)
 fun state():String=if(!supported())"unsupported" else try{if(manager.isUninstallBlocked(admin,context.packageName))"enabled" else "disabled"}catch(_:SecurityException){"unknown"}
 fun enable(){
  check(supported()){ "Cần thiết lập Device Owner hoặc Profile Owner bởi người quản trị." }
  check(store.get("pendingRelease").isNullOrEmpty()){"Đang chờ xác nhận gỡ. Không bật lại bảo vệ."}
  manager.setUninstallBlocked(admin,context.packageName,true)
  check(state()=="enabled"){ "Android chưa xác nhận bật bảo vệ." }
 }
 @Suppress("DEPRECATION")
 fun release(){
  check(supported()){ "MANAGEMENT_PERMISSION_REQUIRED" }
  PolicyEnforcer(context,store).clear()
  manager.setUninstallBlocked(admin,context.packageName,false)
  check(!manager.isUninstallBlocked(admin,context.packageName)){ "UNINSTALL_STILL_BLOCKED" }
  // The command is an explicit parent approval to release this app's own management.
  if(manager.isDeviceOwnerApp(context.packageName))manager.clearDeviceOwnerApp(context.packageName)
  else if(manager.isProfileOwnerApp(context.packageName))manager.clearProfileOwner(admin)
  if(manager.isAdminActive(admin))manager.removeActiveAdmin(admin)
  verifyReleased()
 }
 fun verifyReleased(){
  check(!supported()&&!manager.isAdminActive(admin)&&!manager.isUninstallBlocked(null,context.packageName)){ "MANAGEMENT_RELEASE_REQUIRES_ADMIN" }
  check(org.json.JSONArray(store.get("suspended") ?: "[]").length()==0){"SUSPENSION_RELEASE_NOT_CONFIRMED"}
 }
}
