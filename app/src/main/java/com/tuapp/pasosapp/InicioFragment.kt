package com.tuapp.pasosapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InicioFragment : Fragment() {

    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper
    private lateinit var tvPasosHoy: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvCalorias: TextView
    private lateinit var tvObjetivo: TextView
    private lateinit var progressObjetivo: ProgressBar

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            actualizarUI(intent.getIntExtra("pasos", 0), intent.getDoubleExtra("distanciaKm", 0.0))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_inicio, container, false)
        prefs = requireContext().getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(requireContext())

        tvPasosHoy = view.findViewById(R.id.tvPasosHoy)
        tvDistancia = view.findViewById(R.id.tvDistancia)
        tvCalorias = view.findViewById(R.id.tvCalorias)
        tvObjetivo = view.findViewById(R.id.tvObjetivo)
        progressObjetivo = view.findViewById(R.id.progressObjetivo)

        return view
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val diaGuardado = dbHelper.obtenerDia(hoy)
        actualizarUI(prefs.getInt("pasos_$hoy", 0), diaGuardado?.distanciaKm ?: 0.0)
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(receiver)
    }

    private fun actualizarUI(pasos: Int, distanciaKm: Double) {
        val peso = prefs.getFloat("peso_kg", 70f)
        val calorias = pasos * 0.04 * (peso / 70.0)
        val usarMillas = prefs.getBoolean("usar_millas", false)

        tvPasosHoy.text = pasos.toString()
        tvDistancia.text = if (usarMillas) "Distancia: %.2f mi".format(distanciaKm * 0.621371)
            else "Distancia: %.2f km".format(distanciaKm)
        tvCalorias.text = "Calorías: %.0f kcal".format(calorias)

        val objetivo = prefs.getInt("objetivo_diario", 7000)
        val progreso = if (objetivo > 0) ((pasos.toFloat() / objetivo) * 100).toInt().coerceAtMost(100) else 0
        progressObjetivo.max = 100
        progressObjetivo.progress = progreso
        tvObjetivo.text = if (pasos >= objetivo) "🎉 ¡Objetivo cumplido! ($pasos / $objetivo)"
            else "Objetivo: $pasos / $objetivo pasos ($progreso%)"
    }
}
