package vn.familycare.child

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.location.LocationManager
import android.os.Build

data class AndroidPermissionSnapshot(
 val usage:Boolean,val notifications:Boolean,val fine:Boolean,val coarse:Boolean,
 val calls:Boolean,val locationOn:Boolean,val admin:Boolean
){
 val location get()=fine||coarse
 companion object {
  fun read(context:Context,store:SecureStore):AndroidPermissionSnapshot{
   val telemetry=Telemetry(context,store)
   val lm=context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
   val gps=if(Build.VERSION.SDK_INT>=28)lm.isLocationEnabled else lm.isProviderEnabled(LocationManager.GPS_PROVIDER)||lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
   val admin=(context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(ComponentName(context,CareAdminReceiver::class.java))
   return AndroidPermissionSnapshot(telemetry.usageAllowed(),Build.VERSION.SDK_INT<33||telemetry.permission(Manifest.permission.POST_NOTIFICATIONS),telemetry.permission(Manifest.permission.ACCESS_FINE_LOCATION),telemetry.permission(Manifest.permission.ACCESS_COARSE_LOCATION),telemetry.permission(Manifest.permission.READ_CALL_LOG),gps,admin)
  }
 }
}
