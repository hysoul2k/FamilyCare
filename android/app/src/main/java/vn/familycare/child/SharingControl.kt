package vn.familycare.child

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONObject

/** Only authenticated server policy selects sharing; Android grants remain mandatory. */
object SharingControl {
 fun apply(context:Context,store:SecureStore,policy:JSONObject){
  val notificationAllowed=Build.VERSION.SDK_INT<33||context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
  val enabled=policy.optBoolean("sharingEnabled",true)&&notificationAllowed&&store.get("pendingRelease").isNullOrEmpty()
  if(enabled&&store.get("sharing")!="true")Telemetry(context,store).resumeUploads()
  store.put("sharing",enabled.toString())
 }
}
