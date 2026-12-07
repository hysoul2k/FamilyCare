package vn.familycare.child

import android.Manifest
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.Build
import android.os.CancellationSignal
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class LocationCollector(private val context:Context,private val store:SecureStore) {
 private val telemetry=Telemetry(context,store)
 fun allowed()=telemetry.permission(Manifest.permission.ACCESS_FINE_LOCATION)||telemetry.permission(Manifest.permission.ACCESS_COARSE_LOCATION)
 fun accept(location:Location):String? {
  if(!telemetry.sharing()||!allowed()||!location.hasAccuracy()||!ChildRules.freshLocation(location.time,System.currentTimeMillis(),location.accuracy.toDouble()))return null
  val simulated=location.isFromMockProvider||android.os.Build.MODEL.contains("sdk",ignoreCase=true)||android.os.Build.FINGERPRINT.contains("generic",ignoreCase=true)
  val provider=location.provider?:"unknown"
  val id=telemetry.location(location.latitude,location.longitude,location.accuracy,location.time,simulated,provider) ?: return null
  store.put("lastLocation",JSONObject().put("lat",location.latitude).put("lng",location.longitude).put("accuracy",location.accuracy.toDouble()).put("capturedAt",location.time).put("mock",simulated).put("provider",provider).toString())
  store.put("locationStatus",if(simulated)"Vị trí mô phỏng từ thiết bị thử nghiệm" else "Đã nhận vị trí từ Android")
  return id
 }
 fun providers():List<String> {
  val manager=context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
  val candidates=if(telemetry.permission(Manifest.permission.ACCESS_FINE_LOCATION))listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER) else listOf(LocationManager.NETWORK_PROVIDER)
  return candidates.filter{manager.allProviders.contains(it)&&manager.isProviderEnabled(it)}
 }
 fun capture():String {
  check(telemetry.sharing()){ "Chia sẻ dữ liệu đang dừng." };check(allowed()){ "Hãy cấp quyền vị trí trong Cài đặt." }
  val manager=context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
  val providers=providers();check(providers.isNotEmpty()){ "Bật Vị trí trên điện thoại. Vị trí gần đúng cần nhà cung cấp mạng hỗ trợ." }
  val latch=CountDownLatch(1);val fix=AtomicReference<Location>()
  val cancellations=mutableListOf<CancellationSignal>()
  val listener=object:LocationListener {
   override fun onLocationChanged(location:Location){if(location.hasAccuracy()&&ChildRules.freshLocation(location.time,System.currentTimeMillis(),location.accuracy.toDouble())){fix.set(location);latch.countDown()}}
   override fun onProviderEnabled(provider:String){};override fun onProviderDisabled(provider:String){}
   override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
  }
  try{
   for(provider in providers){
    if(Build.VERSION.SDK_INT>=30){
     val cancellation=CancellationSignal();cancellations.add(cancellation)
     manager.getCurrentLocation(provider,cancellation,context.mainExecutor){location->if(location!=null)listener.onLocationChanged(location)}
    }else manager.requestSingleUpdate(provider,listener,Looper.getMainLooper())
   }
   check(latch.await(20,TimeUnit.SECONDS)){ "Chưa lấy được vị trí sau 20 giây. Kiểm tra GPS hoặc thử ở nơi thoáng." }
   return accept(fix.get() ?: error("Chưa có vị trí.")) ?: error("Quyền vị trí hoặc chia sẻ đã thay đổi.")
  }finally{cancellations.forEach{it.cancel()};manager.removeUpdates(listener)}
 }
}
