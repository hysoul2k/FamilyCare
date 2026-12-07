package vn.familycare.child

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
class DeviceRevokedException: IllegalStateException("Credential thiết bị đã bị thu hồi; chia sẻ đã dừng.")
class DeviceHttpException(val status:Int,message:String="Máy chủ trả lỗi $status. Hãy thử lại."):IllegalStateException(message)

class DeviceApi(baseUrl: String, private val token: String? = null) {
    private val baseUrl=ChildRules.serverUrl(baseUrl,BuildConfig.DEBUG)
    fun request(path: String, body: JSONObject? = null): String {
        val connection = URI(baseUrl.trimEnd('/') + "/api/" + path).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000; connection.readTimeout = 20000
            connection.instanceFollowRedirects = false
            connection.requestMethod = if (body == null) "GET" else "POST"
            connection.setRequestProperty("Accept", "application/json")
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            body?.let {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { stream -> stream.write(it.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                if (status == 401 && token!=null) throw DeviceRevokedException()
                val message=try { JSONObject(connection.errorStream?.bufferedReader()?.use { it.readText().take(8192) } ?: "{}").optString("message","Máy chủ trả lỗi $status") } catch(_:Exception){"Máy chủ trả lỗi $status"}
                throw DeviceHttpException(status,message)
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }
}
