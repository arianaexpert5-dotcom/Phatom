package com.phantom.app.nuvem

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.widget.EditText
import android.widget.LinearLayout
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val BASE = "https://utjeqksetzggabnsednv.supabase.co"
private const val CHAVE = "sb_publishable_EEMXUy4BUKXX6WzwwtZM_g_AIQ8gz6Q"

class Envio(private val tela: Activity, private val estado: (String) -> Unit) {
    var ultima: Location? = null
    private var token: String? = null
    private var email = ""

    private val prefsSeguras: SharedPreferences by lazy {
        val chaveMestra = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            "phantom_sessao", chaveMestra, tela,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }

    fun enviar() {
        val l = ultima
        val idadeSeg = l?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000_000 }
        when {
            l == null || idadeSeg!! > 120 ->
                estado(if (l == null) "Atualiza a localização primeiro" else "Localização com $idadeSeg s, atualiza antes de enviar")
            token != null -> tarefa { gravar(l) }
            temSessaoGuardada() -> tarefa { renovarSessao(); gravar(l) }
            else -> pedirLogin()
        }
    }

    private fun temSessaoGuardada() = prefsSeguras.getString("refresh_token", null) != null

    private fun pedirLogin() {
        val campoEmail = EditText(tela).apply { hint = "Email"; inputType = 33 }
        val senha = EditText(tela).apply { hint = "Palavra-passe"; inputType = 129 }
        val caixa = LinearLayout(tela).apply {
            orientation = LinearLayout.VERTICAL
            addView(campoEmail)
            addView(senha)
        }
        AlertDialog.Builder(tela).setTitle("Entrar no PHANTOM").setView(caixa)
            .setPositiveButton("Entrar") { _, _ ->
                email = campoEmail.text.toString().trim()
                val corpo = JSONObject().put("email", email).put("password", senha.text.toString())
                tarefa {
                    val r = JSONObject(pedir("/auth/v1/token?grant_type=password", corpo))
                    guardarSessao(r)
                    gravar(ultima!!)
                }
            }.show()
    }

    private fun renovarSessao() {
        val refresh = prefsSeguras.getString("refresh_token", null)
            ?: throw Exception("401 sem sessao guardada")
        val corpo = JSONObject().put("refresh_token", refresh)
        val r = JSONObject(pedir("/auth/v1/token?grant_type=refresh_token", corpo))
        guardarSessao(r)
    }

    private fun guardarSessao(r: JSONObject) {
        token = r.getString("access_token")
        prefsSeguras.edit().putString("refresh_token", r.getString("refresh_token")).apply()
        r.optJSONObject("user")?.optString("email")?.let { if (it.isNotEmpty()) email = it }
    }

    private fun limparSessao() {
        token = null
        prefsSeguras.edit().remove("refresh_token").apply()
    }

    private fun gravar(l: Location) {
        val guardado = tela.getSharedPreferences("phantom", Context.MODE_PRIVATE)
        var id = guardado.getString("id_$email", null)
        if (id == null) {
            val novo = JSONObject().put("name", "${Build.MANUFACTURER} ${Build.MODEL}")
            id = JSONArray(pedir("/rest/v1/devices", novo)).getJSONObject(0).getString("id")
            guardado.edit().putString("id_$email", id).apply()
        }
        val bateria = (tela.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        pedir("/rest/v1/locations", JSONObject().put("device_id", id)
            .put("latitude", l.latitude).put("longitude", l.longitude)
            .put("accuracy", l.accuracy.toDouble()).put("battery", bateria))
    }

    private fun tarefa(acao: () -> Unit) {
        estado("A enviar...")
        Thread {
            val resultado = try {
                acao()
                "Enviado para o painel ✅"
            } catch (e: Exception) {
                val msg = e.message ?: "erro desconhecido"
                if (erroDeAutenticacao(msg)) limparSessao()
                "Falhou: $msg"
            }
            tela.runOnUiThread { estado(resultado) }
        }.start()
    }

    private fun erroDeAutenticacao(msg: String) = msg.startsWith("401") || msg.startsWith("403")

    private fun pedir(caminho: String, corpo: JSONObject): String {
        val c = URL(BASE + caminho).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 20000
        c.doOutput = true
        c.setRequestProperty("apikey", CHAVE)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Prefer", "return=representation")
        token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        c.outputStream.use { it.write(corpo.toString().toByteArray()) }
        val codigo = c.responseCode
        val fluxo = if (codigo < 300) c.inputStream else c.errorStream
        val texto = fluxo?.bufferedReader()?.use { it.readText() } ?: ""
        if (codigo >= 300) throw Exception("$codigo $texto")
        return texto
    }
}
