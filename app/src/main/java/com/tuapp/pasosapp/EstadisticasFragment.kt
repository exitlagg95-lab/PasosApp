package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class EstadisticasFragment : Fragment(), Refrescable {

    private lateinit var dbHelper: DBHelper
    private val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val sdfCorto = SimpleDateFormat("dd/MM", Locale.getDefault())
    private lateinit var raiz: View

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_estadisticas, container, false)
        raiz = view
        dbHelper = DBHelper(requireContext())

        view.findViewById<Button>(R.id.btnVerCalendario).setOnClickListener {
            startActivity(Intent(requireContext(), CalendarioActivity::class.java))
        }

                cargarTodo()

        view.findViewById<Button>(R.id.btnBorrarEstadisticas).setOnClickListener {
            confirmarBorrarEstadisticas()
        }

        return view
    }

    private fun cargarTodo() {
        try { cargarHorarioServicio() } catch (e: Exception) { }
        try { cargarGrafico7Dias() } catch (e: Exception) { }
        try { cargarGrafico30Dias() } catch (e: Exception) { }
        try { cargarMejorDia() } catch (e: Exception) { }
        try { cargarComparacionSemanas() } catch (e: Exception) { }
        try { cargarComparacionMeses() } catch (e: Exception) { }
        try { cargarTotalesAcumulados() } catch (e: Exception) { }
    }

    override fun refrescar() {
        cargarTodo()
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
        val etiquetas = fechas.map { sdfCorto.format(sdf.parse(it) ?: Date()) }
        raiz.findViewById<BarChartView>(R.id.chart7Dias).setDatos(pasos, etiquetas)

        val totalPasos = pasos.sum().toInt()
        val promedio = if (pasos.isNotEmpty()) totalPasos / pasos.size else 0
        raiz.findViewById<TextView>(R.id.tvResumen7Dias).text =
            "Últimos 7 días: $totalPasos pasos totales · promedio $promedio/día"
    }

    private fun cargarGrafico30Dias() {
        val fechas = fechasUltimosNDias(30)
        val distancias = fechas.map { dbHelper.obtenerDia(it)?.distanciaKm?.toFloat() ?: 0f }
        val agrupado = distancias.chunked(5).map { it.sum() }
        val etiquetasAgrupadas = (1..agrupado.size).map { "G$it" }
        raiz.findViewById<BarChartView>(R.id.chart30Dias).setDatos(agrupado, etiquetasAgrupadas)

        val totalKm = distancias.sum()
        raiz.findViewById<TextView>(R.id.tvResumen30Dias).text =
            "Últimos 30 días: %.2f km recorridos (agrupados de a 5 días)".format(totalKm)
    }

    private fun cargarMejorDia() {
        val mejor = dbHelper.obtenerMejorDia()
        val texto = if (mejor != null) "Mejor día: ${mejor.fecha} con ${mejor.pasos} pasos"
            else "Todavía no hay suficientes datos"
        raiz.findViewById<TextView>(R.id.tvMejorDia).text = texto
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

        raiz.findViewById<TextView>(R.id.tvComparacionSemanas).text =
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

        raiz.findViewById<TextView>(R.id.tvComparacionMeses).text =
            "Este mes: ${actual.pasos} pasos · ${"%.2f".format(actual.distanciaKm)} km\n" +
            "Mes anterior: ${anterior.pasos} pasos · ${"%.2f".format(anterior.distanciaKm)} km"
    }

    private fun cargarHorarioServicio() {
        val prefs = requireContext().getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        val hoy = sdf.format(Date())
        val fechaInicio = prefs.getString("servicio_fecha_inicio", null)

        val tv = raiz.findViewById<TextView>(R.id.tvHorarioServicio)
        if (fechaInicio != hoy) {
            tv.text = "Conteo de pasos: no se inició hoy"
            return
        }

        val horaInicio = prefs.getString("servicio_hora_inicio", null)
        val horaFin = prefs.getString("servicio_hora_fin", null)

        tv.text = if (horaFin != null) {
            "Conteo de pasos: $horaInicio a $horaFin (detenido)"
        } else {
            "Conteo de pasos: iniciado a las $horaInicio (en curso)"
        }
    }

    private fun cargarTotalesAcumulados() {
        val total = dbHelper.obtenerTotalAcumulado()
        raiz.findViewById<TextView>(R.id.tvTotalesAcumulados).text =
            "Acumulado histórico:\n" +
            "${total.pasos} pasos · ${"%.2f".format(total.distanciaKm)} km · " +
            "${total.calorias.toInt()} kcal · ${total.tiempoSeg / 60} min activos"
    }

    private fun confirmarBorrarEstadisticas() {
        AlertDialog.Builder(requireContext())
            .setTitle("Borrar estadísticas")
            .setMessage("Esto borra todo el historial diario de pasos, distancia y calorías usado en gráficos, comparaciones y calendario. No afecta las rutas GPS ni los resúmenes guardados. ¿Confirmás?")
            .setPositiveButton("Borrar") { _, _ ->
                dbHelper.borrarSoloHistorialDiario()
                Toast.makeText(requireContext(), "Estadísticas borradas", Toast.LENGTH_SHORT).show()
                requireActivity().recreate()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
