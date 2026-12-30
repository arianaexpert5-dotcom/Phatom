package com.phantom.app.localizacao

import android.annotation.SuppressLint
import android.content.Context
import android.location.*
import android.os.*

class Localizador(context: Context, private val aoObter: (Location) -> Unit,
                  private val aoFalhar: (String) -> Unit) {
    private val gestor = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val relogio = Handler(Looper.getMainLooper())
    private var melhor: Location? = null
    private val fim = Runnable {
        parar()
        if (melhor == null) aoFalhar("Localização indisponível")
    }
    private val ouvinte = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            val idade = SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos
            if (idade > 15_000_000_000L) return
            val atual = melhor
            if (atual == null || l.accuracy <= atual.accuracy) {
                melhor = l
                aoObter(l)
            }
        }
        override fun onProviderEnabled(p: String) {}
        override fun onProviderDisabled(p: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    }

    @SuppressLint("MissingPermission")
    fun procurar(): Boolean {
        parar()
        melhor = null
        val fontes = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { gestor.isProviderEnabled(it) }
        if (fontes.isEmpty()) return false
        fontes.forEach { gestor.requestLocationUpdates(it, 1000L, 0f, ouvinte, Looper.getMainLooper()) }
        relogio.postDelayed(fim, 30_000)
        return true
    }

    fun parar() {
        relogio.removeCallbacks(fim)
        gestor.removeUpdates(ouvinte)
    }
}
