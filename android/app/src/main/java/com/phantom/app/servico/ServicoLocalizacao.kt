package com.phantom.app.servico

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.*
import androidx.core.app.NotificationCompat
import com.phantom.app.MainActivity
import com.phantom.app.localizacao.Localizador
import com.phantom.app.nuvem.Cliente

class ServicoLocalizacao : Service() {
    private lateinit var cliente: Cliente
    private var localizador: Localizador? = null
    private val relogio = Handler(Looper.getMainLooper())
    private var modoPerdido = false
    private var alarme: MediaPlayer? = null
    private var vibrador: Vibrator? = null
    private var ultimoEnvio = 0L
    private val intervaloNormalMs = 15 * 60_000L
    private val intervaloCicloMs = 60_000L

    private val ciclo = object : Runnable {
        override fun run() {
            tentarCiclo()
            relogio.postDelayed(this, intervaloCicloMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        cliente = Cliente(this)
        vibrador = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= 26) {
            val canal = NotificationChannel("phantom", "PHANTOM", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(canal)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val notif = notificacao("PHANTOM ativo", "A proteger o teu dispositivo")
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(1, notif)
            }
            relogio.removeCallbacks(ciclo)
            relogio.post(ciclo)
        } catch (e: Exception) {
            stopSelf()
        }
        return START_STICKY
    }

    private fun tentarCiclo() {
        val temPermissao = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!temPermissao) {
            atualizarNotificacao("PHANTOM", "Sem permissao de localizacao - abre a app e ativa de novo a protecao")
            return
        }
        if (!cliente.garantirSessao()) {
            atualizarNotificacao("PHANTOM", "Sem sessao - abre a app e envia uma localizacao")
            return
        }

        // 1) Verifica o modo perdido SEMPRE, a cada ciclo, sem depender do GPS
        try {
            val perdido = cliente.consultarModoPerdido()
            if (perdido != modoPerdido) {
                modoPerdido = perdido
                if (perdido) ativarAlarme() else pararAlarme()
            }
        } catch (e: Exception) {
            // falha de rede ao consultar: mantem o estado atual, tenta outra vez no proximo ciclo
        }

        // 2) Decide se e altura de obter e enviar localizacao
        val agora = SystemClock.elapsedRealtime()
        val deveEnviarAgora = modoPerdido || (agora - ultimoEnvio >= intervaloNormalMs)
        if (!deveEnviarAgora) {
            atualizarNotificacao(
                "PHANTOM ativo" + if (modoPerdido) " — MODO PERDIDO" else "",
                "Proximo envio em breve")
            return
        }

        localizador?.parar()
        localizador = Localizador(this, { l ->
            try {
                cliente.gravarLocalizacao(l)
                ultimoEnvio = SystemClock.elapsedRealtime()
                atualizarNotificacao(
                    "PHANTOM ativo" + if (modoPerdido) " — MODO PERDIDO" else "",
                    "Última localização enviada agora")
            } catch (e: Exception) {
                atualizarNotificacao("PHANTOM", "Falha ao enviar: ${e.message}")
            }
        }, { atualizarNotificacao("PHANTOM", it) })
        localizador?.procurar()
    }

    private fun ativarAlarme() {
        if (alarme != null) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        alarme = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            setDataSource(this@ServicoLocalizacao, uri)
            isLooping = true
            prepare(); start()
        }
        vibrador?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0))
    }

    private fun pararAlarme() {
        alarme?.stop(); alarme?.release(); alarme = null
        vibrador?.cancel()
    }

    private fun notificacao(titulo: String, texto: String): Notification {
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, "phantom")
            .setContentTitle(titulo).setContentText(texto)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(abrir).setOngoing(true).build()
    }

    private fun atualizarNotificacao(titulo: String, texto: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(1, notificacao(titulo, texto))
    }

    override fun onDestroy() {
        relogio.removeCallbacks(ciclo)
        pararAlarme()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null
}
