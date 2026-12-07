package vn.familycare.parent

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Private native session; deliberately independent of WebView/browser cookies. */
class ManagerSession(context:Context) {
 private val prefs=context.getSharedPreferences("native-manager-session",Context.MODE_PRIVATE)
 private fun key():SecretKey {
  val keys=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (keys.getKey("familycare-manager-session",null) as? SecretKey)?.let{return it}
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
   init(KeyGenParameterSpec.Builder("familycare-manager-session",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
  }.generateKey()
 }
 @Synchronized fun cookie():String? {
  if(prefs.getLong("expires",0)<=System.currentTimeMillis()){clear();return null}
  val encoded=prefs.getString("cookie",null)?:return null
  return try{val bytes=Base64.decode(encoded,Base64.NO_WRAP);val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))};String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)}catch(_:Exception){clear();null}
 }
 @Synchronized fun save(header:String){
  val cookie=header.substringBefore(';')
  require(Regex("fc_session=[a-f0-9]{64}").matches(cookie)){"Phiên đăng nhập không hợp lệ."}
  val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())}
  check(prefs.edit().putString("cookie",Base64.encodeToString(cipher.iv+cipher.doFinal(cookie.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)).putLong("expires",System.currentTimeMillis()+604800000L).commit())
 }
 @Synchronized fun clear(){check(prefs.edit().clear().commit())}
}
