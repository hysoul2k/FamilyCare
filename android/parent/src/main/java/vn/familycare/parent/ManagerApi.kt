package vn.familycare.parent

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.util.UUID

class ManagerHttpException(val status:Int,message:String):IllegalStateException(message)
data class ManagerAuthReply(val data:JSONObject,val cookie:String)
class ManagerApi {
 private val requestCookie=ThreadLocal<String?>()
 fun <T> withSession(cookie:String?,action:()->T):T {requestCookie.set(cookie);return try{action()}finally{requestCookie.remove()}}
 val origin=ManagerAccess.apiOrigin(ManagerServerPolicy.validateServer(BuildConfig.BACKEND_URL,BuildConfig.DEBUG))
 fun authenticate(path:String,body:JSONObject):ManagerAuthReply {
  require(path=="auth/login"||path=="auth/register")
  var cookie:String?=null
  val data=execute(path,body,"POST"){cookie=it}
  return ManagerAuthReply(data,cookie?:error("Máy chủ chưa cấp phiên đăng nhập."))
 }
 fun request(path:String,body:JSONObject?=null,method:String=if(body==null)"GET" else "POST"):JSONObject {
  return execute(path,body,method){}
 }
 private fun execute(path:String,body:JSONObject?,method:String,onCookie:(String)->Unit):JSONObject {
  require(!path.startsWith('/')&&!path.contains(".."))
  val conn=URI("$origin/api/$path").toURL().openConnection() as HttpURLConnection
  try{
   conn.requestMethod=method;conn.connectTimeout=12000;conn.readTimeout=20000;conn.instanceFollowRedirects=false
   conn.setRequestProperty("Accept","application/json");conn.setRequestProperty("Origin",origin)
   conn.setRequestProperty("Idempotency-Key",UUID.randomUUID().toString())
   requestCookie.get()?.let{conn.setRequestProperty("Cookie",it)}
   if(body!=null){conn.doOutput=true;conn.setRequestProperty("Content-Type","application/json");conn.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}}
   val status=conn.responseCode
   val raw=(if(status in 200..299)conn.inputStream else conn.errorStream)?.bufferedReader()?.use{it.readText()}?:"{}"
   val value=try{JSONObject(raw)}catch(_:Exception){throw ManagerHttpException(status,"Máy chủ chưa trả dữ liệu hợp lệ.")}
   if(status !in 200..299)throw ManagerHttpException(status,value.optString("message","Chưa thực hiện được yêu cầu ($status)."))
   conn.getHeaderField("Set-Cookie")?.let{onCookie(it)}
   return value
  }finally{conn.disconnect()}
 }
}
