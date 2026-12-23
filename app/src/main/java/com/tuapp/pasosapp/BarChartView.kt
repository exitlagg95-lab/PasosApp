package com.tuapp.pasosapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class BarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var valores: List<Float> = emptyList()
    private var etiquetas: List<String> = emptyList()

    private val paintBarra = Paint().apply { color = Color.parseColor("#4CAF50") }
        private val paintTexto = Paint().apply {
        color = Color.parseColor("#7FD6F2")
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }
    private val paintValor = Paint().apply {
        color = Color.parseColor("#FFFFFF")
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }

    fun setDatos(valores: List<Float>, etiquetas: List<String>) {
        this.valores = valores
        this.etiquetas = etiquetas
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        try {
            dibujarGrafico(canvas)
        } catch (e: Exception) {
            // Si algo falla al dibujar, no tiramos la app, solo no se ve el gráfico
        }
    }

    private fun dibujarGrafico(canvas: Canvas) {
        if (valores.isEmpty()) return

        val maxValor = valores.maxOrNull()?.takeIf { it > 0 } ?: 1f
        val ancho = width.toFloat()
        val alto = height.toFloat()
        if (ancho <= 0f || alto <= 0f) return

        val margenInferior = 60f
        val margenSuperior = 30f
        val alturaDisponible = alto - margenInferior - margenSuperior
        val anchoBarra = ancho / valores.size
        val espacio = anchoBarra * 0.25f

        for (i in valores.indices) {
            val valor = valores[i]
            val alturaBarra = (valor / maxValor) * alturaDisponible
            val left = i * anchoBarra + espacio / 2
            val right = (i + 1) * anchoBarra - espacio / 2
            val top = margenSuperior + (alturaDisponible - alturaBarra)
            val bottom = margenSuperior + alturaDisponible

            canvas.drawRect(left, top, right, bottom, paintBarra)

            if (valor > 0) {
                canvas.drawText(
                    if (valor % 1f == 0f) valor.toInt().toString() else "%.1f".format(valor),
                    (left + right) / 2, top - 8f, paintValor
                )
            }

            if (i < etiquetas.size) {
                canvas.drawText(etiquetas[i], (left + right) / 2, alto - 15f, paintTexto)
            }
        }
    }
}
