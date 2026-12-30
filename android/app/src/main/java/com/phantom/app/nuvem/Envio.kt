package com.phantom.app.nuvem

import android.app.Activity
import android.app.AlertDialog
import android.location.Location
import android.os.SystemClock
import android.widget.EditText
import android.widget.LinearLayout
import org.json.JSONObject

class Envio(private val tela: Activity, private val estado: (String) -> Unit) {
    var ultima: Location? = null
    val cliente = Cliente(tela)

    fun enviar() {
        val l = ultima
        val idadeSeg = l?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000_000 }
        if (l == null || idadeSeg!! > 120) {
            estado(if (l == null) "Atualiza a localização primeiro" else "Localização com $idadeSeg s, atualiza antes de enviar")
        } else tarefa(l)
    }

    private fun tarefa(l: Location) {
        estado("A enviar...")
        Thread {
            val resultado = try {
                if (!cliente.garantirSessao()) {
                    if (cliente.temSessaoGuardada()) throw Exception("401 sessao expirada")
                    tela.runOnUiThread { pedirLogin(l) }
                    return@Thread
                }
                cliente.gravarLocalizacao(l)
                "Enviado para o painel ✅"
            } catch (e: Exception) { "Falhou: ${e.message}" }
            tela.runOnUiThread { estado(resultado) }
        }.start()
    }

    private fun pedirLogin(l: Location) {
        val campoEmail = EditText(tela).apply { hint = "Email"; inputType = 33 }
        val senha = EditText(tela).apply { hint = "Palavra-passe"; inputType = 129 }
        val caixa = LinearLayout(tela).apply {
            orientation = LinearLayout.VERTICAL
            addView(campoEmail); addView(senha)
        }
        AlertDialog.Builder(tela).setTitle("Entrar no PHANTOM").setView(caixa)
            .setPositiveButton("Entrar") { _, _ ->
                val corpo = JSONObject().put("email", campoEmail.text.toString().trim())
                    .put("password", senha.text.toString())
                estado("A entrar...")
                Thread {
                    val resultado = try {
                        cliente.aplicarSessao(JSONObject(cliente.pedir("POST", "/auth/v1/token?grant_type=password", corpo)))
                        cliente.gravarLocalizacao(l)
                        "Enviado para o painel ✅"
                    } catch (e: Exception) { "Falhou: ${e.message}" }
                    tela.runOnUiThread { estado(resultado) }
                }.start()
            }.show()
    }
}
