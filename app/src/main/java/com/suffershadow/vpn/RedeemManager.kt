package com.suffershadow.vpn

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object RedeemManager {
    private const val SUPABASE_URL = "http://46.8.225.27:8080"
    private const val SUPABASE_ANON_KEY = "sb_publishable_U8scDtQmhf830Pb5r65jxw_paP_dRRa"
    
    private const val PREF_NAME = "suffer"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_VIP_END = "vip_end_date"
    private const val KEY_IS_VIP = "is_vip"

    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id == null) {
            id = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    // YENİ: VIP Kontrolü artık Telefon Numarası (phoneId) ile yapılıyor
    suspend fun checkVip(context: Context, phoneId: String): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
        if (phoneId.isEmpty()) return@withContext Pair(false, null)
        
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        
        try {
            // Kullanıcının VIP bitiş tarihini users tablosundan çekiyoruz
            val url = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId&select=vip_end_date")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", "suffer_shadow_gizli_anahtar_123")

            if (conn.responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)
                if (jsonArray.length() > 0) {
                    val obj = jsonArray.getJSONObject(0)
                    val endDateStr = obj.optString("vip_end_date", "")
                    
                    if (endDateStr.isNotEmpty() && endDateStr != "null") {
                        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                        sdf.timeZone = TimeZone.getTimeZone("UTC")
                        val endDate = try { sdf.parse(endDateStr.replace("Z", "").substringBefore(".")) } catch (ex: Exception) { null }
                        
                        if (endDate != null && Date().before(endDate)) {
                            // VIP hala geçerli
                            prefs.edit().putBoolean(KEY_IS_VIP, true).putString(KEY_VIP_END, endDateStr).apply()
                            return@withContext Pair(true, endDateStr)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // İnternet yoksa veya hata olursa eski kayıtlı veriyi kontrol et
            val cachedIsVip = prefs.getBoolean(KEY_IS_VIP, false)
            val cachedEnd = prefs.getString(KEY_VIP_END, null)
            if (cachedIsVip && cachedEnd != null) {
                return@withContext Pair(true, cachedEnd)
            }
        }
        // VIP yok veya süresi dolmuş
        prefs.edit().putBoolean(KEY_IS_VIP, false).apply()
        return@withContext Pair(false, null)
    }

    // YENİ: Kodu kullanınca VIP'yi cihaza değil, Hesaba (phone_id) yazıyoruz
    suspend fun redeemCode(context: Context, code: String, phoneId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanCode = code.trim().toUpperCase()
        
        try {
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(cleanCode.toByteArray())
            val codeHash = digest.fold("") { str, it -> str + "%02x".format(it) }

            // 1. Kodu ara
            val url = URL("$SUPABASE_URL/rest/v1/redeem_codes?code_hash=eq.$codeHash&select=*")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", "suffer_shadow_gizli_anahtar_123")

            if (conn.responseCode !in 200..299) return@withContext Pair(false, "Sunucu Hatası: ${conn.responseCode}")

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(response)
            
            if (jsonArray.length() == 0) return@withContext Pair(false, "Geçersiz kod.")
            
            val codeData = jsonArray.getJSONObject(0)
            if (codeData.optBoolean("is_used", false)) return@withContext Pair(false, "Bu kod daha önce kullanılmış.")
            
            // 2. Kodu "kullanıldı" olarak işaretle (Yarış durumunu önlemek için atomik)
            val id = codeData.getString("id")
            val updateUrl = URL("$SUPABASE_URL/rest/v1/redeem_codes?id=eq.$id")
            val updateConn = updateUrl.openConnection() as HttpURLConnection
            updateConn.requestMethod = "PATCH"
            updateConn.doOutput = true
            updateConn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            updateConn.setRequestProperty("X-VPS-Auth", "suffer_shadow_gizli_anahtar_123")
            updateConn.setRequestProperty("Content-Type", "application/json")
            
            val os = OutputStreamWriter(updateConn.outputStream)
            os.write(JSONObject().put("is_used", true).toString())
            os.flush()
            os.close()

            if (updateConn.responseCode !in 200..299) {
                 return@withContext Pair(false, "Kod kullanılamadı, lütfen tekrar deneyin.")
            }
            
            // 3. VIP süresini kullanıcının hesabına (users tablosuna) ekle
            val days = codeData.optInt("duration_days", 30)
            val endDateMs = System.currentTimeMillis() + (days * 24L * 60L * 60L * 1000L)
            
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val endDateStr = sdf.format(Date(endDateMs))

            val vipUpdateUrl = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId")
            val vipConn = vipUpdateUrl.openConnection() as HttpURLConnection
            vipConn.requestMethod = "PATCH"
            vipConn.doOutput = true
            vipConn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            vipConn.setRequestProperty("X-VPS-Auth", "suffer_shadow_gizli_anahtar_123")
            vipConn.setRequestProperty("Content-Type", "application/json")
            
            val vipJson = JSONObject().put("vip_end_date", endDateStr)
            val vos = OutputStreamWriter(vipConn.outputStream)
            vos.write(vipJson.toString())
            vos.flush()
            vos.close()
                
            return@withContext Pair(true, "$days Günlük VIP Başarıyla Aktif Edildi!")
            
        } catch (e: Exception) {
            return@withContext Pair(false, "Bağlantı hatası: ${e.message}")
        }
    }
}
