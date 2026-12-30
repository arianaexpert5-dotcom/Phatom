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
            ativo = !ativo
            val intencao = Intent(this, ServicoLocalizacao::class.java)
            if (ativo) {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intencao) else startService(intencao)
                ecra.protecao.text = "Desativar proteção automática"
            } else {
                stopService(intencao)
                ecra.protecao.text = "Ativar proteção automática"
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
