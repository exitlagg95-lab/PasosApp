package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CalendarioActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var tvMesAno: TextView
    private lateinit var grid: GridLayout
    private val calendarioActual = Calendar.getInstance()
    private var mejorFecha: String? = null

    private val nombresMes = arrayOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )
    private val diasSemana = arrayOf("L", "M", "X", "J", "V", "S", "D")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendario)
        title = "Calendario de actividad"

        dbHelper = DBHelper(this)
        tvMesAno = findViewById(R.id.tvMesAno)
        grid = findViewById(R.id.gridCalendario)

        mejorFecha = dbHelper.obtenerMejorDia()?.fecha

        findViewById<Button>(R.id.btnMesAnterior).setOnClickListener {
            calendarioActual.add(Calendar.MONTH, -1)
            dibujarMes()
        }
        findViewById<Button>(R.id.btnMesSiguiente).setOnClickListener {
            calendarioActual.add(Calendar.MONTH, 1)
            dibujarMes()
        }

        dibujarMes()
    }

    private fun dpToPx(dp: Int): Int {
        val density = resources.displayMetrics.density
        return (dp * density).toInt()
    }

    private fun dibujarMes() {
        grid.removeAllViews()
        grid.columnCount = 7

        val mes = calendarioActual.get(Calendar.MONTH)
        val anio = calendarioActual.get(Calendar.YEAR)
        tvMesAno.text = "${nombresMes[mes]} $anio"

        // Encabezado con las letras de los días
        for (nombreDia in diasSemana) {
            val tv = TextView(this)
            tv.text = nombreDia
            tv.gravity = Gravity.CENTER
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(0, dpToPx(4), 0, dpToPx(8))
            val params = GridLayout.LayoutParams()
            params.width = 0
            params.height = GridLayout.LayoutParams.WRAP_CONTENT
            params.columnSpec = GridLayout.spec(diasSemana.indexOf(nombreDia), 1f)
            tv.layoutParams = params
            grid.addView(tv)
        }

        val mesAnoStr = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendarioActual.time)
        val pasosPorDia = dbHelper.obtenerPasosPorMes(mesAnoStr)
        val objetivo = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
            .getInt("objetivo_diario", 7000)

        val calTemp = calendarioActual.clone() as Calendar
        calTemp.set(Calendar.DAY_OF_MONTH, 1)
        // Calendar.DAY_OF_WEEK: domingo=1 ... sábado=7. Queremos que la semana empiece en lunes.
        var primerDiaSemana = calTemp.get(Calendar.DAY_OF_WEEK) - 2
        if (primerDiaSemana < 0) primerDiaSemana += 7

        val diasEnMes = calTemp.getActualMaximum(Calendar.DAY_OF_MONTH)

        // Celdas vacías antes del día 1
        for (i in 0 until primerDiaSemana) {
            val vacio = TextView(this)
            val params = GridLayout.LayoutParams()
            params.width = 0
            params.height = dpToPx(48)
            params.columnSpec = GridLayout.spec(i, 1f)
            vacio.layoutParams = params
            grid.addView(vacio)
        }

        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        for (dia in 1..diasEnMes) {
            val fechaStr = "%s-%02d".format(mesAnoStr, dia)
            val pasos = pasosPorDia[fechaStr] ?: 0

            val celda = TextView(this)
            celda.text = if (fechaStr == mejorFecha) "⭐$dia" else dia.toString()
            celda.gravity = Gravity.CENTER
            celda.textSize = 13f
            celda.setPadding(dpToPx(2), dpToPx(10), dpToPx(2), dpToPx(10))

            val color = when {
                pasos == 0 -> "#E0E0E0"
                pasos < objetivo / 2 -> "#FFCDD2"
                pasos < objetivo -> "#FFF9C4"
                else -> "#A5D6A7"
            }
            celda.setBackgroundColor(Color.parseColor(color))

            if (fechaStr == hoy) {
                celda.setTypeface(null, Typeface.BOLD)
            }

            val params = GridLayout.LayoutParams()
            params.width = 0
            params.height = dpToPx(48)
            params.setMargins(dpToPx(1), dpToPx(1), dpToPx(1), dpToPx(1))
            params.columnSpec = GridLayout.spec((dia - 1 + primerDiaSemana) % 7, 1f)
            celda.layoutParams = params

            celda.setOnClickListener { mostrarDetalleDia(fechaStr, pasos) }
            grid.addView(celda)
        }
    }

    private fun mostrarDetalleDia(fecha: String, pasosRapido: Int) {
        val dia = dbHelper.obtenerDia(fecha)
        val mensaje = if (dia != null) {
            "Pasos: ${dia.pasos}\nDistancia: %.2f km\nCalorías: %.0f kcal\nTiempo activo: %d min".format(
                dia.distanciaKm, dia.calorias, dia.tiempoSeg / 60
            )
        } else {
            "No hay datos registrados para este día."
        }
        val esMejor = fecha == mejorFecha
        AlertDialog.Builder(this)
            .setTitle(if (esMejor) "⭐ $fecha (¡tu mejor día!)" else fecha)
            .setMessage(mensaje)
            .setPositiveButton("Cerrar", null)
            .show()
    }
}
