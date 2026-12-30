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

    private val ciclo = object : Runnable {
        override fun run() {
            tentarCiclo()
            relogio.postDelayed(this, if (modoPerdido) 60_000L else 15 * 60_000L)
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
        atualizarNotificacao("PHANTOM", "A verificar sessao...")
        if (!cliente.garantirSessao()) {
            atualizarNotificacao("PHANTOM", "Sem sessao - abre a app e envia uma localizacao")
            return
        }
        atualizarNotificacao("PHANTOM", "A obter localizacao...")
        val iniciou = localizador?.parar().let {
            localizador = Localizador(this, { l ->
                try {
                    atualizarNotificacao("PHANTOM", "A gravar localizacao...")
                    cliente.gravarLocalizacao(l)
                    atualizarNotificacao("PHANTOM", "A consultar modo perdido...")
                    val perdido = cliente.consultarModoPerdido()
                    atualizarNotificacao("PHANTOM", "modo_perdido=" + perdido + " id=" + (cliente.idDispositivo() ?: "null"))
                    if (perdido != modoPerdido) {
                        modoPerdido = perdido
                        if (perdido) ativarAlarme() else pararAlarme()
                    }
                } catch (e: Exception) {
                    atualizarNotificacao("PHANTOM", "Falha: ${e.message}")
                }
            }, { atualizarNotificacao("PHANTOM", "Sem localizacao: $it") })
            localizador?.procurar()
        }
        if (iniciou == false) atualizarNotificacao("PHANTOM", "GPS/rede desativados")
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
