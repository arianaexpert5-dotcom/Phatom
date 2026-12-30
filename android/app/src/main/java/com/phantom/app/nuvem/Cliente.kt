package com.phantom.app.nuvem

import android.content.Context
import android.content.SharedPreferences
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val BASE = "https://utjeqksetzggabnsednv.supabase.co"
private const val CHAVE = "sb_publishable_EEMXUy4BUKXX6WzwwtZM_g_AIQ8gz6Q"

class Cliente(private val contexto: Context) {
    private var token: String? = null
    private var email = ""

    private val prefsSeguras: SharedPreferences by lazy {
        val chaveMestra = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            "phantom_sessao", chaveMestra, contexto,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }

    fun temSessaoGuardada() = prefsSeguras.getString("refresh_token", null) != null

    fun aplicarSessao(r: JSONObject) {
        token = r.getString("access_token")
        prefsSeguras.edit().putString("refresh_token", r.getString("refresh_token")).apply()
        r.optJSONObject("user")?.optString("email")?.let { if (it.isNotEmpty()) email = it }
    }

    private fun limparSessao() {
        token = null
        prefsSeguras.edit().remove("refresh_token").apply()
    }

    fun garantirSessao(): Boolean {
        if (token != null) return true
        val refresh = prefsSeguras.getString("refresh_token", null) ?: return false
        return try {
            val r = JSONObject(pedir("POST", "/auth/v1/token?grant_type=refresh_token",
                JSONObject().put("refresh_token", refresh)))
            aplicarSessao(r)
            true
        } catch (e: Exception) { false }
    }

    private fun idPrefs() = contexto.getSharedPreferences("phantom", Context.MODE_PRIVATE)
    fun idDispositivo(): String? = idPrefs().getString("id_$email", null)

    fun gravarLocalizacao(l: Location) {
        var id = idDispositivo()
        if (id == null) {
            val novo = JSONObject().put("name", "${Build.MANUFACTURER} ${Build.MODEL}")
            id = JSONArray(pedir("POST", "/rest/v1/devices", novo)).getJSONObject(0).getString("id")
            idPrefs().edit().putString("id_$email", id).apply()
        }
        val bateria = (contexto.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        pedir("POST", "/rest/v1/locations", JSONObject().put("device_id", id)
            .put("latitude", l.latitude).put("longitude", l.longitude)
            .put("accuracy", l.accuracy.toDouble()).put("battery", bateria))
    }

    fun consultarModoPerdido(): Boolean {
        val id = idDispositivo() ?: return false
        val c = URL(BASE + "/rest/v1/devices?id=eq.$id&select=lost_mode").openConnection() as HttpURLConnection
        c.setRequestProperty("apikey", CHAVE)
        token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        c.connectTimeout = 15000; c.readTimeout = 15000
        if (c.responseCode >= 300) return false
        val arr = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
        return arr.length() > 0 && arr.getJSONObject(0).optBoolean("lost_mode", false)
    }

    fun pedir(metodo: String, caminho: String, corpo: JSONObject? = null): String {
        val c = URL(BASE + caminho).openConnection() as HttpURLConnection
        c.requestMethod = metodo
        c.connectTimeout = 20000; c.readTimeout = 20000
        c.setRequestProperty("apikey", CHAVE)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Prefer", "return=representation")
        token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        if (corpo != null) {
            c.doOutput = true
            c.outputStream.use { it.write(corpo.toString().toByteArray()) }
        }
        val codigo = c.responseCode
        val fluxo = if (codigo < 300) c.inputStream else c.errorStream
        val texto = fluxo?.bufferedReader()?.use { it.readText() } ?: ""
        if (codigo >= 300) {
            if (codigo == 401 || codigo == 403) limparSessao()
            throw Exception("$codigo $texto")
        }
        return texto
    }
}
