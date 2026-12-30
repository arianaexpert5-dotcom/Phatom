package com.phantom.app.mapa

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

class Mapa(context: Context) {
    val vista: MapView
    init {
        Configuration.getInstance().userAgentValue = context.packageName
        vista = MapView(context)
        vista.setMultiTouchControls(true)
        vista.controller.setZoom(12.0)
        vista.controller.setCenter(GeoPoint(-25.96, 32.46))
    }

    fun mostrar(lat: Double, lon: Double, precisao: Float) {
        val ponto = GeoPoint(lat, lon)
        vista.overlays.clear()
        val circulo = Polygon(vista)
        circulo.points = Polygon.pointsAsCircle(ponto, precisao.toDouble())
        circulo.fillPaint.color = 0x302196F3
        circulo.outlinePaint.strokeWidth = 2f
        vista.overlays.add(circulo)
        val marcador = Marker(vista)
        marcador.position = ponto
        marcador.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        vista.overlays.add(marcador)
        vista.controller.setZoom(17.0)
        vista.controller.setCenter(ponto)
        vista.invalidate()
    }
}
