package com.tuapp.pasosapp

import android.app.AlertDialog
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class EstadisticasActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val sdfCorto = SimpleDateFormat("dd/MM", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_estadisticas)
            dbHelper = DBHelper(this)

            title = "Estadísticas"

            cargarGrafico7Dias()
            cargarGrafico30Dias()
            cargarMejorDia()
            cargarComparacionSemanas()
            cargarComparacionMeses()
            cargarTotalesAcumulados()
        } catch (e: Exception) {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            AlertDialog.Builder(this)
                .setTitle("Error al cargar estadísticas")
                .setMessage(sw.toString())
                .setPositiveButton("Cerrar") { _, _ -> finish() }
                .setCancelable(false)
                .show()
        }
    }

    private fun fechasUltimosNDias(n: Int): List<String> {
        val cal = Calendar.getInstance()
        val lista = mutableListOf<String>()
        for (i in (n - 1) downTo 0) {
            cal.time = Date()
            cal.add(Calendar.DAY_OF_YEAR, -i)
            lista.add(sdf.format(cal.time))
        }
        return lista
    }

    private fun cargarGrafico7Dias() {
        val fechas = fechasUltimosNDias(7)
        val pasos = fechas.map { dbHelper.obtenerDia(it)?.pasos?.toFloat() ?: 0f }
        val etiquetas = fechas.map {
            sdfCorto.format(sdf.parse(it) ?: Date())
        }
        findViewById<BarChartView>(R.id.chart7Dias).setDatos(pasos, etiquetas)

        val totalPasos = pasos.sum().toInt()
        val promedio = if (pasos.isNotEmpty()) totalPasos / pasos.size else 0
        findViewById<TextView>(R.id.tvResumen7Dias).text =
            "Últimos 7 días: $totalPasos pasos totales · promedio $promedio/día"
    }

    private fun cargarGrafico30Dias() {
        val fechas = fechasUltimosNDias(30)
        val distancias = fechas.map { dbHelper.obtenerDia(it)?.distanciaKm?.toFloat() ?: 0f }
        val agrupado = distancias.chunked(5).map { it.sum() }
        val etiquetasAgrupadas = (1..agrupado.size).map { "G$it" }
        findViewById<BarChartView>(R.id.chart30Dias).setDatos(agrupado, etiquetasAgrupadas)

        val totalKm = distancias.sum()
        findViewById<TextView>(R.id.tvResumen30Dias).text =
            "Últimos 30 días: %.2f km recorridos (agrupados de a 5 días)".format(totalKm)
    }

    private fun cargarMejorDia() {
        val mejor = dbHelper.obtenerMejorDia()
        val texto = if (mejor != null) {
            "Mejor día: ${mejor.fecha} con ${mejor.pasos} pasos"
        } else {
            "Todavía no hay suficientes datos"
        }
        findViewById<TextView>(R.id.tvMejorDia).text = texto
    }

    private fun cargarComparacionSemanas() {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY

        cal.time = Date()
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        val inicioSemanaActual = sdf.format(cal.time)
        val finSemanaActual = sdf.format(Date())

        cal.add(Calendar.DAY_OF_YEAR, -7)
        val inicioSemanaAnterior = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, 6)
        val finSemanaAnterior = sdf.format(cal.time)

        val actual = dbHelper.obtenerResumenRango(inicioSemanaActual, finSemanaActual)
        val anterior = dbHelper.obtenerResumenRango(inicioSemanaAnterior, finSemanaAnterior)

        findViewById<TextView>(R.id.tvComparacionSemanas).text =
            "Esta semana: ${actual.pasos} pasos · ${"%.2f".format(actual.distanciaKm)} km\n" +
            "Semana anterior: ${anterior.pasos} pasos · ${"%.2f".format(anterior.distanciaKm)} km"
    }

    private fun cargarComparacionMeses() {
        val cal = Calendar.getInstance()
        val mesActual = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

        cal.time = Date()
        cal.add(Calendar.MONTH, -1)
        val mesAnterior = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(cal.time)

        val actual = dbHelper.obtenerResumenMes(mesActual)
        val anterior = dbHelper.obtenerResumenMes(mesAnterior)

        findViewById<TextView>(R.id.tvComparacionMeses).text =
            "Este mes: ${actual.pasos} pasos · ${"%.2f".format(actual.distanciaKm)} km\n" +
            "Mes anterior: ${anterior.pasos} pasos · ${"%.2f".format(anterior.distanciaKm)} km"
    }

    private fun cargarTotalesAcumulados() {
        val total = dbHelper.obtenerTotalAcumulado()
        findViewById<TextView>(R.id.tvTotalesAcumulados).text =
            "Acumulado histórico:\n" +
            "${total.pasos} pasos · ${"%.2f".format(total.distanciaKm)} km · " +
            "${total.calorias.toInt()} kcal · ${total.tiempoSeg / 60} min activos"
    }
}
