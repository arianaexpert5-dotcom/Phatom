package com.phantom.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var texto: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        texto = TextView(this).apply { text = "PHANTOM pronto"; textSize = 20f }
        val botao = Button(this).apply {
            text = "Obter localização"
            setOnClickListener { localizar() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 250, 48, 48)
            addView(botao)
            addView(texto)
        })
    }

    @SuppressLint("MissingPermission")
    private fun localizar() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION), 1)
            return
        }
        val gestor = getSystemService(LOCATION_SERVICE) as LocationManager
        val fonte = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { gestor.isProviderEnabled(it) }
        if (fonte == null) {
            texto.text = "Liga a localização do telefone"
            return
        }
        texto.text = "A procurar..."
        gestor.requestSingleUpdate(fonte, object : LocationListener {
            override fun onLocationChanged(l: Location) {
                texto.text = "Latitude: ${l.latitude}\nLongitude: ${l.longitude}\nPrecisão: ${l.accuracy} m"
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }, Looper.getMainLooper())
    }
}
