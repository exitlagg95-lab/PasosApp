package com.tuapp.pasosapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

class CircularGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var progreso = 0f
    private val startAngle = 150f
    private val sweepTotal = 240f
    private val strokeWidthDp = 22f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#1B3350")
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val rect = RectF()

    fun setProgreso(p: Float) {
        progreso = p.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        try {
            val density = resources.displayMetrics.density
            val strokeWidth = strokeWidthDp * density
            trackPaint.strokeWidth = strokeWidth
            progressPaint.strokeWidth = strokeWidth
            val inset = strokeWidth / 2
            rect.set(inset, inset, w - inset, h - inset)

            progressPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.parseColor("#39E27A"), Color.parseColor("#2BD9FF"),
                Shader.TileMode.CLAMP
            )
        } catch (e: Exception) { }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        try {
            canvas.drawArc(rect, startAngle, sweepTotal, false, trackPaint)
            canvas.drawArc(rect, startAngle, sweepTotal * progreso, false, progressPaint)
        } catch (e: Exception) { }
    }
}
