package com.tuapp.pasosapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment

class ActividadFragment : Fragment() {

    private lateinit var tvEstado: TextView
    private lateinit var tvCronometro: TextView
    private lateinit var tvVelocidadRitmo: TextView
    private lateinit var btnToggle: Button

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            actualizarEstado(
                intent.getBooleanExtra("estaCaminando", false),
                intent.getLongExtra("duracionCaminataSeg", 0L),
                intent.getDoubleExtra("velocidadKmh", 0.0),
                intent.getDoubleExtra("ritmoMinPorKm", 0.0)
            )
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_actividad, container, false)
        tvEstado = view.findViewById(R.id.tvEstadoCaminata)
        tvCronometro = view.findViewById(R.id.tvCronometro)
        tvVelocidadRitmo = view.findViewById(R.id.tvVelocidadRitmo)
        btnToggle = view.findViewById(R.id.btnToggleServicio)
        btnToggle.setOnClickListener { toggleServicio() }
        return view
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
        actualizarBoton()
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(receiver)
    }

    private fun toggleServicio() {
        val intent = Intent(requireContext(), StepForegroundService::class.java)
        if (StepForegroundService.isRunning) {
            requireContext().stopService(intent)
            Toast.makeText(requireContext(), "Conteo de pasos detenido", Toast.LENGTH_SHORT).show()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                requireContext().startForegroundService(intent)
            } else {
                requireContext().startService(intent)
            }
            Toast.makeText(requireContext(), "Conteo de pasos iniciado", Toast.LENGTH_SHORT).show()
        }
        view?.postDelayed({ actualizarBoton() }, 500)
    }

    private fun actualizarBoton() {
        btnToggle.text = if (StepForegroundService.isRunning) "⏹ Detener conteo de pasos" else "▶ Iniciar conteo de pasos"
    }

    private fun actualizarEstado(estaCaminando: Boolean, duracionSeg: Long, velKmh: Double, ritmoMinKm: Double) {
        if (estaCaminando) {
            tvEstado.text = "🚶 Caminando"
            tvCronometro.text = "Tiempo: %02d:%02d".format(duracionSeg / 60, duracionSeg % 60)
            tvVelocidadRitmo.text = if (velKmh > 0)
                "Velocidad: %.1f km/h · Ritmo: %.1f min/km".format(velKmh, ritmoMinKm)
            else "Velocidad: calculando..."
        } else {
            tvEstado.text = "⏸ Detenido"
            tvCronometro.text = ""
            tvVelocidadRitmo.text = ""
        }
    }
}
