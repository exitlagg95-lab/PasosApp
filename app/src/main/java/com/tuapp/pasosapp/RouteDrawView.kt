package com.tuapp.pasosapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class RouteDrawView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var puntos: List<Pair<Double, Double>> = emptyList()

    private val paintLinea = Paint().apply {
        color = Color.parseColor("#4CAF50")
        strokeWidth = 6f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }
    private val paintInicio = Paint().apply { color = Color.parseColor("#2196F3") }
    private val paintFin = Paint().apply { color = Color.parseColor("#F44336") }

    fun setPuntos(puntos: List<Pair<Double, Double>>) {
        this.puntos = puntos
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        try {
            dibujar(canvas)
        } catch (e: Exception) { }
    }

       private fun dibujar(canvas: Canvas) {
        if (puntos.isEmpty()) return

        if (puntos.size == 1) {
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawCircle(cx, cy, 16f, paintInicio)
            return
        }

        val lats = puntos.map { it.first }
        val lons = puntos.map { it.second }
        val minLat = lats.min(); val maxLat = lats.max()
        val minLon = lons.min(); val maxLon = lons.max()
        val rangoLat = (maxLat - minLat).takeIf { it > 0.00001 } ?: 0.0001
        val rangoLon = (maxLon - minLon).takeIf { it > 0.00001 } ?: 0.0001

        val margen = 40f
        val ancho = width.toFloat() - margen * 2
        val alto = height.toFloat() - margen * 2
        if (ancho <= 0 || alto <= 0) return

        fun x(lon: Double) = margen + ((lon - minLon) / rangoLon * ancho).toFloat()
        fun y(lat: Double) = margen + alto - ((lat - minLat) / rangoLat * alto).toFloat()

        for (i in 0 until puntos.size - 1) {
            val (lat1, lon1) = puntos[i]
            val (lat2, lon2) = puntos[i + 1]
            canvas.drawLine(x(lon1), y(lat1), x(lon2), y(lat2), paintLinea)
        }

        val inicio = puntos.first()
        val fin = puntos.last()
        canvas.drawCircle(x(inicio.second), y(inicio.first), 14f, paintInicio)
        canvas.drawCircle(x(fin.second), y(fin.first), 14f, paintFin)
    }
}
