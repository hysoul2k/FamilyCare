package vn.familycare.child

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Transparent management channel; data collection follows parent policy and OS grants. */
class SyncService:Service(),LocationListener {
 companion object { @Volatile var running=false;private set;const val REFRESH_PERMISSIONS="REFRESH_PERMISSIONS" }
 private val worker=Executors.newSingleThreadScheduledExecutor()
 private val locationWorker=Executors.newSingleThreadExecutor()
 private val locationPending=AtomicBoolean(false)
 private val main=Handler(Looper.getMainLooper())
 private lateinit var store:SecureStore
 private lateinit var notification:Notification
 private var locations:LocationManager?=null
 private var permissionState=""
 @Volatile private var nextAttempt=0L
 private var failures=0
 override fun onCreate(){
  super.onCreate();store=SecureStore(this)
  if(store.token()==null){stopSelf();return}
  SharingControl.apply(this,store,JSONObject(store.get("policy")?:"{}"))
  val nm=getSystemService(NOTIFICATION_SERVICE) as NotificationManager
  nm.createNotificationChannel(NotificationChannel("sharing","Quản lý Family Care",NotificationManager.IMPORTANCE_LOW))
  val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
  notification=Notification.Builder(this,"sharing").setSmallIcon(android.R.drawable.ic_menu_myplaces).setContentTitle("Family Care · Thiết bị được quản lý").setContentText("Chia sẻ theo chính sách của ba mẹ và quyền Android đã cấp.").setContentIntent(open).setOngoing(true).build()
  try{promote(false);running=true;refreshPermissionSources()}catch(e:Exception){store.put("sharing","false");store.put("status","Chưa bật được dịch vụ quản lý: ${e.message}");stopSelf();return}
  worker.scheduleWithFixedDelay({
   try{
    if(store.token()==null){stopSelf();return@scheduleWithFixedDelay}
    if(System.currentTimeMillis()<nextAttempt)return@scheduleWithFixedDelay
    SyncEngine(this).sync();failures=0;nextAttempt=System.currentTimeMillis()+30000
    if(store.token()==null)stopSelf() else main.post{if(running)refreshPermissionSources()}
   }catch(_:DeviceRevokedException){store.put("sharing","false");stopSelf()}
   catch(e:Exception){failures++;val delay=ChildRules.retrySeconds(failures);nextAttempt=System.currentTimeMillis()+delay*1000;store.put("syncFailures",failures.toString());store.put("status","Chưa đồng bộ được; giữ dữ liệu và thử lại sau $delay giây. ${e.message?:"Kiểm tra mạng."}")}
  },0,5,TimeUnit.SECONDS)
 }
 private fun promote(location:Boolean){
  if(Build.VERSION.SDK_INT>=34)startForeground(1,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or if(location)ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
  else startForeground(1,notification)
 }
 private fun refreshPermissionSources(){
  if(!running)return
  val collector=LocationCollector(this,store)
  val withLocation=store.get("sharing")=="true"&&collector.allowed()
  val providers=if(withLocation)collector.providers() else emptyList()
  val precise=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED
  val state="$withLocation:$precise:${providers.joinToString()}"
  if(state==permissionState)return
  locations?.removeUpdates(this)
  try{
   promote(withLocation)
   locations=getSystemService(LOCATION_SERVICE) as LocationManager
   for(provider in providers)locations!!.requestLocationUpdates(provider,30000,0f,this)
   permissionState=state
   if(withLocation&&providers.isNotEmpty())requestFreshLocation()
   else if(withLocation)store.put("locationStatus","Quyền đã cấp nhưng chưa có nguồn vị trí. Kiểm tra Vị trí/GPS; vị trí gần đúng cần nhà cung cấp mạng hỗ trợ.")
   else if(!collector.allowed())store.put("locationStatus","Chưa cấp quyền vị trí Android.")
  }catch(_:SecurityException){
   permissionState="";locations?.removeUpdates(this);promote(false)
   store.put("locationStatus","Android chưa cho cập nhật vị trí. Mở app và kiểm tra quyền vị trí; quản lý vẫn hoạt động.")
  }
 }
 private fun requestFreshLocation(){
  if(!running||!locationPending.compareAndSet(false,true))return
  store.put("locationStatus","Đang lấy vị trí hiện tại từ Android…")
  locationWorker.execute{
   try{ChildActions(this).shareLocation()}
   catch(e:Exception){if(running)store.put("locationStatus",e.message?:"Chưa lấy được vị trí. Kiểm tra GPS và thử lại.")}
   finally{locationPending.set(false)}
  }
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  // Legacy STOP intents cannot change the parent's sharing policy.
  if(running&&store.token()!=null){refreshPermissionSources();nextAttempt=0}
  return START_NOT_STICKY
 }
 override fun onLocationChanged(location:Location){try{if(store.token()!=null)LocationCollector(this,store).accept(location)}catch(_:Exception){store.put("locationStatus","Chưa lưu được vị trí; kiểm tra quyền và bộ nhớ.")}}
 override fun onProviderEnabled(provider:String){permissionState="";refreshPermissionSources()}
 override fun onProviderDisabled(provider:String){permissionState="";refreshPermissionSources();store.put("locationStatus","Nguồn vị trí đã tắt. Kiểm tra cài đặt GPS.")}
 override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
 override fun onBind(intent:Intent?)=null
 override fun onDestroy(){running=false;main.removeCallbacksAndMessages(null);store.put("sharing","false");locations?.removeUpdates(this);locationWorker.shutdownNow();worker.shutdownNow();super.onDestroy()}
}
