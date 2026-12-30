package com.phantom.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import com.phantom.app.localizacao.Localizador
import com.phantom.app.mapa.Mapa
import com.phantom.app.ui.Ecra
import com.phantom.app.servico.ServicoLocalizacao
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var mapa: Mapa
    private lateinit var ecra: Ecra
    private lateinit var localizador: Localizador
    private var ultimos = ""
    private val envio by lazy { com.phantom.app.nuvem.Envio(this) { ecra.estado.text = it } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mapa = Mapa(this)
        ecra = Ecra(this, mapa.vista)
        localizador = Localizador(this, ::mostrar) { ecra.estado.text = it }
        ecra.botao.setOnClickListener { atualizar() }
        ecra.enviar.setOnClickListener { envio.enviar() }
        var ativo = false
        ecra.protecao.setOnClickListener {
            val temFina = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val temAproximada = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!ativo && !temFina && !temAproximada) {
                ecra.estado.text = "Ativa a localização primeiro (toca em Atualizar localização)"
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)
                return@setOnClickListener
            }
            if (!ativo && Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
            }
            val intencao = Intent(this, ServicoLocalizacao::class.java)
            try {
                if (!ativo) {
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(intencao) else startService(intencao)
                    ativo = true
                    ecra.protecao.text = "Desativar proteção automática"
                } else {
                    stopService(intencao)
                    ativo = false
                    ecra.protecao.text = "Ativar proteção automática"
                }
            } catch (e: Exception) {
                ecra.estado.text = "Não consegui ativar: ${e.message}"
            }
        }
        ecra.verErro.setOnClickListener {
            val f = java.io.File(filesDir, "ultimo_erro.txt")
            val texto = if (f.exists()) f.readText() else "Sem erros registados."
            android.app.AlertDialog.Builder(this).setTitle("Último erro")
                .setMessage(texto).setPositiveButton("Fechar", null).show()
        }
        ecra.testarAlarme.setOnClickListener {
            try {
                val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                val mp = android.media.MediaPlayer()
                mp.setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM).build())
                mp.setDataSource(this, uri)
                mp.prepare(); mp.start()
                ecra.estado.text = "A tocar teste de alarme..."
            } catch (e: Exception) {
                ecra.estado.text = "Falha no alarme: ${e.message}"
            }
        }
        setContentView(ecra.raiz)
    }

    private fun atualizar() {
        val permissoes = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION)
        if (permissoes.none { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            requestPermissions(permissoes, 1)
            return
        }
        marcarAnterior()
        ecra.estado.text = if (localizador.procurar()) "A procurar..." else "GPS desativado"
    }

    private fun mostrar(l: Location) {
        envio.ultima = l
        val hora = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(l.time))
        val origem = if (l.provider == "gps") "GPS" else "Rede"
        ultimos = "Latitude: ${l.latitude}\nLongitude: ${l.longitude}\n" +
            "Precisão: ${l.accuracy.toInt()} m | Origem: $origem\nObtida em: $hora"
        ecra.detalhes.text = ultimos
        ecra.estado.text = "Localização obtida"
        mapa.mostrar(l.latitude, l.longitude, l.accuracy)
    }

    private fun marcarAnterior() {
        if (ultimos.isNotEmpty()) ecra.detalhes.text = "ANTERIOR (não é atual)\n$ultimos"
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        if (r.any { it == PackageManager.PERMISSION_GRANTED }) atualizar()
        else ecra.estado.text = "Permissão negada (ativa nas definições da app)"
    }

    override fun onResume() {
        super.onResume()
        mapa.vista.onResume()
    }

    override fun onPause() {
        localizador.parar()
        marcarAnterior()
        if (ecra.estado.text != "Permissão negada (ativa nas definições da app)") ecra.estado.text = "Toca para atualizar"
        mapa.vista.onPause()
        super.onPause()
    }
}
