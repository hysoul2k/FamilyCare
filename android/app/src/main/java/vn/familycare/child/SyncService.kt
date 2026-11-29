package vn.familycare.child

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Explicitly started while visible, with an always-visible stop notification. */
class SyncService:Service(),LocationListener {
 companion object { @Volatile var running=false;private set }
 private val worker=Executors.newSingleThreadScheduledExecutor()
 private lateinit var store:SecureStore
 private var locations:LocationManager?=null
 private var nextAttempt=0L
 private var failures=0
 override fun onCreate(){
  super.onCreate();store=SecureStore(this)
  val nm=getSystemService(NOTIFICATION_SERVICE) as NotificationManager
  nm.createNotificationChannel(NotificationChannel("sharing","Chia sẻ Family Care",NotificationManager.IMPORTANCE_LOW))
  val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
  val stop=PendingIntent.getService(this,1,Intent(this,SyncService::class.java).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE)
  val notification=Notification.Builder(this,"sharing").setSmallIcon(android.R.drawable.ic_menu_myplaces).setContentTitle("Family Care đang chia sẻ").setContentText("Dữ liệu theo quyền con đã cấp. Chạm để xem hoặc dừng chia sẻ.").setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null,"Dừng chia sẻ",stop).build()).build()
  val collector=LocationCollector(this,store);val hasLocation=collector.allowed()
  try {
   if(Build.VERSION.SDK_INT>=34)startForeground(1,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or if(hasLocation)ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0) else startForeground(1,notification)
   running=true
   if(hasLocation){
    locations=getSystemService(LOCATION_SERVICE) as LocationManager
    for(provider in collector.providers())try{locations!!.requestLocationUpdates(provider,60000,25f,this)}catch(_:SecurityException){store.put("locationStatus","Quyền vị trí đã thay đổi. Dừng rồi bật lại chia sẻ.")}
   }
  }catch(e:Exception){store.put("sharing","false");store.put("status","Không bật được dịch vụ: ${e.message}");stopSelf();return}
  worker.scheduleWithFixedDelay({
   try{
    if(store.token()==null||(store.get("sharing")!="true"&&store.get("pendingRelease").isNullOrEmpty())){stopSelf();return@scheduleWithFixedDelay}
    if(System.currentTimeMillis()<nextAttempt)return@scheduleWithFixedDelay
    SyncEngine(this).sync();failures=0;nextAttempt=System.currentTimeMillis()+30000
    if(store.token()==null||(store.get("sharing")!="true"&&store.get("pendingRelease").isNullOrEmpty()))stopSelf()
   }catch(e:DeviceRevokedException){store.put("sharing","false");stopSelf()}
   catch(e:Exception){failures++;val delay=ChildRules.retrySeconds(failures);nextAttempt=System.currentTimeMillis()+delay*1000;store.put("syncFailures",failures.toString());store.put("status","Chưa đồng bộ được; giữ dữ liệu và thử lại sau $delay giây. ${e.message ?: "Kiểm tra mạng."}")}
  },0,5,TimeUnit.SECONDS)
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {if(intent?.action=="STOP"){store.put("sharing","false");stopSelf()};return START_NOT_STICKY}
 override fun onLocationChanged(location:Location){try{if(store.token()!=null)LocationCollector(this,store).accept(location)}catch(_:Exception){store.put("locationStatus","Chưa lưu được vị trí; kiểm tra quyền và bộ nhớ.")}}
 override fun onProviderEnabled(provider:String){};override fun onProviderDisabled(provider:String){store.put("locationStatus","Nguồn vị trí đã tắt. Kiểm tra cài đặt GPS.")}
 override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
 override fun onBind(intent:Intent?)=null
 override fun onDestroy(){running=false;store.put("sharing","false");locations?.removeUpdates(this);worker.shutdownNow();super.onDestroy()}
}
